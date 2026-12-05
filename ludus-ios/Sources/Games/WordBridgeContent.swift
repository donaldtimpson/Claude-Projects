import Foundation

// MARK: - Rana's Editor — content, rules and a small grammar (no UI here)
//
// Every sentence is a list of stones: words, commas and end marks, each its own stone. An item
// lists EVERY order it accepts ("any grammatical order that fits the picture"); the bank holds the
// stones of all of them plus traps (The/the, Rome/rome, their/there/they're, its/it's, dogs/dog's…).
// Punctuation follows the school's Harvey deck (Lesson 18): period ends a statement or a command,
// question mark a question, exclamation point strong feeling; a comma in a series of three or
// more ("red, white, and blue" — the series comma), after an opening word ("Yes, I will come"),
// and before *and*/*but* joining two sentences ("We ran, and we won"). Capitals per Lesson 19.
//
// LUDUS_SELFCHECK parses every accepted order with the little grammar below, lints its capitals
// and commas, proves every trap stone wrong where it could go, and searches (an Earley parser
// pruning dead prefixes) for EVERY sentence the bank can make — any of its stones, any order. Each
// one the grammar accepts that says all an answer says must be accepted by the item or listed in
// its `reject` (reviewed by hand: grammatical, but not what the picture/cue says). Sentences using a
// wrong-by-meaning trap (a joining word, a saying's wrong word) are counted as hand-checked.

enum WBKind: Int, CaseIterable {
    case hear        // I: picture + spoken sentence, 3–4 stones, end mark already laid
    case picture     // say what you see: any order, . or ?
    case capitals    // The/the, Rome/rome, I/i; . ? ! by meaning
    case commas      // lists, opening words, the name of the one spoken to
    case apostrophes // its/it's, dog's/dogs, their/there/they're, to/two/too…
    case fix         // a laid sentence with 1–2 wrong stones: tap one, swap it
    case idiom       // meaning → idiom, or idiom → meaning
    case join        // two short sentences → one, with and / but / because
}

/// When each kind fades in (GameKit `tier`); older kinds stay as review.
let wbKindStarts: [Double] = [1, 2.5, 3.3, 4.6, 5.8, 7.0, 8.0, 9.0]

let wbMarks: Set<String> = [".", "?", "!"]

struct WBItem {
    let kind: WBKind
    var orders: [[String]]            // every accepted order (stones, end mark last)
    var pile: [String] = []           // the bank (filled in by `wbFinish`)
    var traps: [String] = []
    var pic: String = ""
    var cue: String = ""              // shown (and said by 🔊) — never the answer, except `hear`
    var title: String = ""
    var rule: String = ""             // the one-line rule a miss on this item's focus shows
    var reject: [String] = []         // reviewed grammatical orders that don't fit the picture/cue
    var meaningTraps: Set<String> = [] // traps that are wrong by MEANING (checked by hand, not grammar)
    var fixedOrder = false            // idioms: the words of a saying don't move
    // fix-the-sentence
    var shown: [String] = []          // the sentence as Rana found it (mistakes in)
    var fixes: [Int: String] = [:]    // slot → the right stone
    var id: String { (orders.first ?? shown).joined(separator: " ") + "#\(kind.rawValue)" }
}

/// "The big dog is brown . | The brown dog is big ." → orders. A token "[a_cat|a_dog|a_bird]"
/// expands to every order of that series: "a cat , a dog , and a bird".
func wbOrders(_ s: String) -> [[String]] {
    var out: [[String]] = []
    for alt in s.components(separatedBy: " | ") {
        var partial: [[String]] = [[]]
        for tok in alt.split(separator: " ").map(String.init) {
            if tok.hasPrefix("[") {
                let parts = tok.dropFirst().dropLast().split(separator: "|").map { $0.split(separator: "_").map(String.init) }
                var series: [[String]] = []
                for p in wbPermutations(Array(parts.indices)) {
                    var w: [String] = []
                    for (k, i) in p.enumerated() {
                        if k > 0 { w.append(",") }
                        if k == p.count - 1 { w.append("and") }
                        w += parts[i]
                    }
                    series.append(w)
                }
                partial = partial.flatMap { a in series.map { a + $0 } }
            } else {
                partial = partial.map { $0 + [tok] }
            }
        }
        out += partial
    }
    return out
}

func wbPermutations<T>(_ a: [T]) -> [[T]] {
    if a.count <= 1 { return [a] }
    var out: [[T]] = []
    for i in a.indices {
        var rest = a; let x = rest.remove(at: i)
        out += wbPermutations(rest).map { [x] + $0 }
    }
    return out
}

private func toks(_ s: String) -> [String] { s.split(separator: " ").map(String.init) }

// MARK: Builders

private func hear(_ s: String, _ pic: String) -> WBItem {
    WBItem(kind: .hear, orders: wbOrders(s), pic: pic)
}

/// A build-from-the-bank item. `marks` = every end mark in the bank (default chosen by meaning).
private func build(_ kind: WBKind, _ s: String, _ pic: String, cue: String = "", traps: [String] = [],
                   marks: String? = nil, rule: String = "", meaning: [String] = [], reject: [String] = []) -> WBItem {
    var it = WBItem(kind: kind, orders: wbOrders(s), traps: traps, pic: pic, cue: cue, rule: rule,
                    reject: reject, meaningTraps: Set(meaning))
    if let m = marks { it.traps += m.map(String.init) }   // marks given explicitly (incl. the right one)
    else { it.traps += wbDefaultMarks(kind, it.orders) }
    return it
}

private func wbDefaultMarks(_ kind: WBKind, _ orders: [[String]]) -> [String] {
    let used = Set(orders.compactMap(\.last))
    if kind == .picture { return ["."] + ["?"] }
    if used == ["."] { return [".", "?"] }
    if used == ["?"] { return ["?", ".", "!"] }
    return [".", "?", "!"]
}

/// "{Rome>rome}" = the right stone Rome, shown wrongly as rome.
private func fix(_ s: String, extras: [String], rule: String, meaning: [String] = []) -> WBItem {
    var right: [String] = [], shown: [String] = [], fixes: [Int: String] = [:]
    for t in toks(s) {
        if t.hasPrefix("{") {
            let p = t.dropFirst().dropLast().split(separator: ">").map(String.init)
            fixes[right.count] = p[0]; right.append(p[0]); shown.append(p[1])
        } else { right.append(t); shown.append(t) }
    }
    var it = WBItem(kind: .fix, orders: [right], traps: extras, rule: rule, meaningTraps: Set(meaning))
    it.shown = shown; it.fixes = fixes
    it.pile = fixes.keys.sorted().map { fixes[$0]! } + extras
    return it
}

/// Both directions of one saying.
private func idiom(_ saying: String, trap: String, meaning: String, mtrap: String, pic: String, reject: [String] = []) -> [WBItem] {
    let s = toks(saying).dropLast().joined(separator: " ") + (toks(saying).last ?? "")
    let m = toks(meaning).dropLast().joined(separator: " ") + (toks(meaning).last ?? "")
    var a = WBItem(kind: .idiom, orders: wbOrders(saying), traps: [trap], pic: pic,
                   cue: "It means: \(m)", title: "BUILD THE SAYING",
                   rule: "*\(s)* means: \(m)", meaningTraps: [trap])
    a.fixedOrder = true
    var b = WBItem(kind: .idiom, orders: wbOrders(meaning), traps: [mtrap], pic: pic,
                   cue: "\(s)", title: "WHAT DOES IT MEAN?",
                   rule: "*\(s)* means: \(m)", reject: reject, meaningTraps: [mtrap])
    b.fixedOrder = false
    return [a, b]
}

private func join(_ a: String, _ b: String, _ s: String, traps: [String] = [], rule: String, meaning: [String] = [],
                  reject: [String] = []) -> WBItem {
    WBItem(kind: .join, orders: wbOrders(s), traps: traps + ["."], cue: "\(a)  \(b)", rule: rule,
           reject: reject, meaningTraps: Set(meaning))
}

// MARK: The items

private let rCap = "A sentence begins with a capital letter."
private let rName = "Names of people, places, and days begin with a capital."
private let rList = "Use a comma between things in a list — even before *and*."
private let rOpen = "Put a comma after an opening word or phrase."
private let rCall = "Set off the name of the person you speak to with a comma."
private let rJoin = "Two sentences joined by *and* or *but* get a comma before it."
private let rBut = "*but* joins two things that don't match. " + rJoin

let wbItems: [WBItem] = wbFinishAll([
    // I — hear it, build it (the end mark is laid for you)
    hear("The cat naps .", "🐱💤"), hear("The dog digs .", "🐶🕳️"), hear("A bird sings .", "🐦🎵"),
    hear("Fish can swim .", "🐟🌊"), hear("The baby cries .", "👶😭"), hear("I see you .", "👀"),
    hear("We like cake .", "🍰"), hear("Frogs eat flies .", "🐸🪰"), hear("Pigs love mud .", "🐷"),
    hear("The bus stops .", "🚌🛑"), hear("Bees make honey .", "🐝🍯"), hear("Mom hugs me .", "🤗"),
    hear("We won the cup !", "🏆🎉"), hear("The sun is hot .", "☀️🥵"), hear("The duck can swim .", "🦆"),
    hear("I love my cat .", "🐱❤️"), hear("The fox is red .", "🦊"), hear("Look at me !", "🤸"),

    // III — say what you see: any order that fits the picture
    build(.picture, "The big balloon is red . | The red balloon is big .", "🎈"),
    build(.picture, "The cat is on the mat .", "🐱🟫", reject: ["The mat is on the cat ."]),
    build(.picture, "Can a fish climb a tree ?", "🐟🌳❓", reject: ["Can a tree climb a fish ?"]),
    build(.picture, "Where is my hat ?", "🎩❓"),
    build(.picture, "Do you like apples ?", "🍎❓", reject: ["Do apples like you ?"]),
    build(.picture, "The frog sits on a log .", "🐸🪵", reject: ["The log sits on a frog ."]),
    build(.picture, "Is the water cold ?", "🏊🥶"),
    build(.picture, "My cat has soft fur . | My soft cat has fur .", "🐱"),
    build(.picture, "The owl sleeps all day .", "🦉😴☀️"),
    build(.picture, "Who ate the last cookie ?", "🍪❓"),
    build(.picture, "Tom and Ann swim . | Ann and Tom swim .", "🏊‍♂️🏊‍♀️"),
    build(.picture, "The cat and the dog sleep . | The dog and the cat sleep .", "🐱🐶💤"),
    build(.picture, "We play in the park .", "🛝"),
    build(.picture, "The moon is big and bright . | The moon is bright and big .", "🌕"),
    build(.picture, "The bird is in the nest .", "🐦🪺", reject: ["The nest is in the bird ."]),

    // III — capitals are real; end marks by meaning
    build(.capitals, "The dog runs to the park .", "🐕🌳", rule: rCap, reject: ["The park runs to the dog ."]),
    build(.capitals, "We went to Rome .", "🏛️", traps: ["rome"], rule: rName),
    build(.capitals, "Ana lives in Rome .", "👧🏛️", traps: ["ana", "rome"], rule: rName, reject: ["Rome lives in Ana ."]),
    build(.capitals, "I like my red hat .", "🎩", traps: ["i"], rule: "*I* is always a capital."),
    build(.capitals, "What a tall tree !", "🌳", rule: "Strong feeling ends with an *exclamation point* ( ! )"),
    build(.capitals, "What a big cake !", "🎂", rule: "Strong feeling ends with an *exclamation point* ( ! )"),
    build(.capitals, "How fast the horse runs !", "🐎💨", rule: "Strong feeling ends with an *exclamation point* ( ! )"),
    build(.capitals, "Watch out for the bee !", "🐝⚠️", marks: "!?", rule: "A warning ends with an *exclamation point* ( ! )"),
    build(.capitals, "Can we go to Rome on Monday ? | Can we go on Monday to Rome ?", "🏛️📅",
          traps: ["rome", "monday"], rule: rName, reject: ["Can we go on Rome to Monday ?", "Can we go to Monday on Rome ?"]),
    build(.capitals, "Is the baby asleep ?", "👶💤", rule: "A question ends with a *question mark* ( ? )"),
    build(.capitals, "Leo plays in Rome .", "👦🏛️", traps: ["leo", "rome"], rule: rName, reject: ["Rome plays in Leo ."]),
    build(.capitals, "Where is the cat ?", "🐱❓", rule: "A question ends with a *question mark* ( ? )"),
    build(.capitals, "Rome is big and old . | Rome is old and big .", "🏛️", traps: ["rome"], rule: rName),
    build(.capitals, "How tall the giraffe is ! | How tall is the giraffe ?", "🦒",
          rule: "*How tall the giraffe is!* feels; *How tall is the giraffe?* asks."),

    // V — commas, each its own stone
    build(.commas, "We need [eggs|milk|bread] .", "🥚🥛🍞", rule: rList),
    build(.commas, "I see [a_cat|a_dog|a_bird] .", "🐱🐶🐦", rule: rList),
    build(.commas, "We visited [Rome|Paris|London] .", "🏛️🗼🎡", traps: ["paris"], rule: rList),
    build(.commas, "Yes , I like cake .", "🍰", cue: "Do you like cake?", rule: rOpen),
    build(.commas, "Yes , I can swim .", "🏊", cue: "Can you swim?", rule: rOpen, reject: ["Yes , can I swim ?"]),
    build(.commas, "First , wash your hands .", "🧼🙌", cue: "Before we eat…", marks: ".?", rule: rOpen),
    build(.commas, "After lunch , we played . | We played after lunch .", "🍽️⚽", rule: rOpen),
    build(.commas, "On Monday , we swim . | We swim on Monday .", "📅🏊", traps: ["monday"], rule: rOpen),
    build(.commas, "Mom , can we go to the park ? | Can we go to the park , Mom ?", "🛝", cue: "Ask Mom.",
          traps: ["mom"], rule: rCall, reject: ["Mom , we can go to the park .", "Mom , we can go to the park !"]),
    build(.commas, "Wow , that cake is huge !", "🎂😮", marks: "!?", rule: rOpen,
          reject: ["Wow , is that cake huge ?", "Wow , is that huge cake ?", "Wow , that is huge cake !"]),
    build(.commas, "Oh no , the milk spilled !", "🥛💦", marks: "!?", rule: rOpen),
    build(.commas, "When the bell rang , we ran outside . | We ran outside when the bell rang .", "🔔🏃",
          rule: "When the *when* part comes first, a comma follows it.",
          reject: ["When the bell ran , we rang outside .", "When the bell ran outside , we rang .", "When the bell rang outside , we ran .",
                   "When we ran , the bell rang outside .", "When we ran outside , the bell rang .", "When we rang , the bell ran outside .",
                   "When we rang outside , the bell ran .", "We ran when the bell rang outside .", "We rang outside when the bell ran .",
                   "We rang when the bell ran outside ."]),

    // V — apostrophes and sound-alike words
    build(.apostrophes, "The cat licked its paw .", "🐱🐾", traps: ["it's"], reject: ["The paw licked its cat ."]),
    build(.apostrophes, "The bird built its nest .", "🐦🪺", traps: ["it's"], reject: ["The nest built its bird ."]),
    build(.apostrophes, "It's raining again .", "🌧️", traps: ["Its"]),
    build(.apostrophes, "The dog's bone is big .", "🐶🦴", traps: ["dogs"], reject: ["The big bone is dogs .", "The bone is big dogs .", "The dog's big bone is dogs .", "The dog's bone is big dogs ."]),
    build(.apostrophes, "The dogs are wet .", "🐶🐶💦", traps: ["dog's"], reject: ["The dog's dogs are wet ."]),
    build(.apostrophes, "Their dog is big .", "👧👦🐕", cue: "Whose dog?", traps: ["There", "They're"]),
    build(.apostrophes, "There is a frog in the pond .", "🐸💧", traps: ["Their", "They're"],
          reject: ["There is a pond in the frog .", "There is the frog in a pond .", "There is the pond in a frog ."]),
    build(.apostrophes, "They're playing tag .", "🏃‍♀️🏃", traps: ["Their", "There"]),
    build(.apostrophes, "You're my best friend .", "🤝", traps: ["Your"]),
    build(.apostrophes, "Is that your coat ?", "🧥", traps: ["you're"]),
    build(.apostrophes, "I ate two apples .", "🍎🍎", traps: ["to"]),
    build(.apostrophes, "We went to the beach .", "🏖️", traps: ["two"]),
    build(.apostrophes, "Can I come too ?", "🙋", traps: ["to", "two"], marks: "?"),
    build(.apostrophes, "We can't find the key .", "🔑❓", traps: ["cant"]),
    build(.apostrophes, "Who's at the door ?", "🚪✊", traps: ["Whose"]),
    build(.apostrophes, "Whose hat is this ?", "🎩❓", traps: ["Who's"]),
    build(.apostrophes, "We swam in the sea .", "🏊🌊", traps: ["see"]),
    build(.apostrophes, "The knight rode a white horse . | The white knight rode a horse .", "🛡️🐴", traps: ["night", "road"], meaning: ["night"],
          reject: ["The horse rode a white knight .", "The white horse rode a knight ."]),
    build(.apostrophes, "The bear ate the berries .", "🐻🫐", traps: ["bare"], reject: ["The berries ate the bear ."]),

    // VII — fix the sentence
    fix("{The>the} dog ate {its>it's} bone .", extras: ["they're"], rule: ""),
    fix("My friends lost {their>there} kite .", extras: ["they're"], rule: ""),
    fix("{I>i} live in {Rome>rome} .", extras: ["Live"], rule: ""),
    fix("Where is my hat {?>.}", extras: ["!"], rule: "A question ends with a *question mark* ( ? )"),
    fix("{You're>Your} late for {your>you're} lesson .", extras: ["You"], rule: ""),
    fix("The {dog's>dogs} tail is long .", extras: ["Dog's"], rule: ""),
    fix("Can we go {to>too} the park {?>.}", extras: ["two", "!"], rule: ""),
    fix("{Who's>Whose} knocking at the door ?", extras: ["Who"], rule: ""),
    fix("We need eggs {,>.} milk , and bread .", extras: ["?"], rule: rList),
    fix("{After>after} lunch , we went {to>two} the lake .", extras: ["too"], rule: ""),
    fix("Mom {,>.} can we have {our>hour} lunch now ?", extras: ["?"], rule: rCall),
    fix("{It's>Its} time for {your>you're} bath .", extras: ["It"], rule: ""),
    fix("{What>what} a big {bear>bare} !", extras: ["?"], rule: ""),
    fix("We saw {Ana>ana} on {Sunday>sunday} .", extras: [], rule: rName),

    // IX — idioms, both ways
] + idiom("It is raining cats and dogs .", trap: "frogs", meaning: "It is raining very hard .", mtrap: "softly", pic: "🌧️🐱🐶")
  + idiom("That test was a piece of cake .", trap: "pie", meaning: "That test was very easy .", mtrap: "hard", pic: "📝🍰")
  + idiom("She is as busy as a bee .", trap: "snail", meaning: "She is working very hard .", mtrap: "slowly", pic: "🐝👩‍🍳")
  + idiom("He was as quiet as a mouse .", trap: "lion", meaning: "He was very quiet .", mtrap: "loud", pic: "🐭🤫")
  + idiom("My uncle is a couch potato .", trap: "carrot", meaning: "My uncle sits around all day .", mtrap: "runs", pic: "🛋️🥔📺")
  + idiom("I am all ears .", trap: "eyes", meaning: "I am listening closely .", mtrap: "talking", pic: "👂👂")
  + idiom("She spilled the beans .", trap: "peas", meaning: "She told the secret .", mtrap: "kept", pic: "🫘🤭")
  + idiom("It cost an arm and a leg .", trap: "ear", meaning: "It cost a lot of money .", mtrap: "little", pic: "💰💸")
  + idiom("Kayla has a green thumb .", trap: "red", meaning: "Kayla is good at growing plants .", mtrap: "bad", pic: "👍🌱",
          reject: ["Kayla is at growing good plants ."])
  + idiom("I feel under the weather .", trap: "over", meaning: "I feel sick .", mtrap: "great", pic: "🤒🌧️")
  + idiom("We are in the same boat .", trap: "car", meaning: "We have the same problem .", mtrap: "different", pic: "🚣🚣‍♀️")
  + idiom("He hit the hay .", trap: "grass", meaning: "He went to bed .", mtrap: "school", pic: "🛌💤")
  + idiom("Hold your horses !", trap: "cows", meaning: "Wait a minute !", mtrap: "year", pic: "🐎✋")
  + [
    // IX — join two sentences
    join("It rained.", "We stayed inside.", "We stayed inside because it rained . | Because it rained , we stayed inside .",
         traps: ["but", "It"], rule: "*because* tells why.", meaning: ["but"],
         reject: ["It rained because we stayed inside .", "It rained inside because we stayed .", "We stayed because it rained inside .",
                  "Because it rained inside , we stayed .", "Because we stayed , it rained inside .", "Because we stayed inside , it rained ."]),
    join("I was hungry.", "I ate an apple.", "I ate an apple because I was hungry . | Because I was hungry , I ate an apple .",
         traps: ["but"], rule: "*because* tells why.", meaning: ["but"],
         reject: ["I was hungry because I ate an apple .", "Because I ate an apple , I was hungry ."]),
    join("The sun came out.", "The snow melted.", "The snow melted because the sun came out . | Because the sun came out , the snow melted . | Because the sun came out , snow melted .",
         traps: ["but"], rule: "*because* tells why.", meaning: ["but"],
         reject: ["The snow came because the sun melted out .", "The snow came out because the sun melted .", "The snow melted out because the sun came .",
                  "The sun came because the snow melted out .", "The sun came out because the snow melted .", "The sun melted because the snow came out .",
                  "The sun melted out because the snow came .", "Because the snow came , the sun melted out .", "Because the snow came out , the sun melted .",
                  "Because the snow melted , the sun came out .", "Because the snow melted out , the sun came .", "Because the sun came , the snow melted out .",
                  "Because the sun melted , the snow came out .", "Because the sun melted out , the snow came .",
                  "Because snow came , the sun melted out .", "Because snow came out , the sun melted .", "Because snow melted , the sun came out .",
                  "Because snow melted out , the sun came .", "Because the sun came , snow melted out .", "Because the sun melted , snow came out .",
                  "Because the sun melted out , snow came ."]),
    join("It was cold.", "We went swimming.", "It was cold , but we went swimming . | We went swimming , but it was cold .",
         traps: ["because"], rule: rBut, meaning: ["because"]),
    join("The box was heavy.", "Ben lifted it.", "The box was heavy , but Ben lifted it . | Ben lifted the box , but it was heavy .",
         traps: ["because"], rule: rBut, meaning: ["because"],
         reject: ["Ben lifted it , but the box was heavy .", "Ben was heavy , but it lifted the box .",
                  "Ben was heavy , but the box lifted it .", "The box lifted Ben , but it was heavy .", "The box lifted it , but Ben was heavy .",
                  "The box was heavy , but it lifted Ben ."]),
    join("I like cats.", "My sister likes dogs.", "I like cats , but my sister likes dogs . | My sister likes dogs , but I like cats . | My sister likes dogs , but I like my cats .",
         traps: ["because"], rule: rBut, meaning: ["because"],
         reject: ["I like dogs , but my sister likes cats .", "My sister likes cats , but I like dogs .", "My sister likes cats , but I like my dogs .",
                  "My sister likes my cats , but I like dogs .", "My sister likes my dogs , but I like cats ."]),
    join("We were tired.", "We kept walking.", "We were tired , but we kept walking . | We kept walking , but we were tired .",
         traps: ["because"], rule: rBut, meaning: ["because"]),
    join("The dog barked.", "The cat ran away.", "The dog barked , and the cat ran away . | The cat ran away , and the dog barked .",
         rule: rJoin, reject: ["The cat barked , and the dog ran away .", "The cat barked away , and the dog ran .", "The cat ran , and the dog barked away .",
                               "The dog barked away , and the cat ran .", "The dog ran , and the cat barked away .", "The dog ran away , and the cat barked ."]),
    join("Mia sang.", "Leo played the drum.", "Mia sang , and Leo played the drum . | Leo played the drum , and Mia sang .",
         rule: rJoin, reject: ["Leo played Mia , and the drum sang .", "Leo sang , and Mia played the drum .", "Leo sang , and the drum played Mia .",
                               "Mia played Leo , and the drum sang .", "Mia played the drum , and Leo sang .", "Mia sang , and the drum played Leo ."]),
    join("The horse was old.", "The horse was lame.", "The horse was old and lame . | The horse was lame and old .",
         rule: "Say the same part once: *old and lame*."),
    join("I see a dog.", "I see a boy.", "I see a dog and a boy . | I see a boy and a dog .",
         rule: "Say the same part once: *a dog and a boy*."),
])

/// Fills each item's bank: every stone of every accepted order (most copies any order needs),
/// plus the traps; from the capitals tier on, the first word's small-letter twin is a trap too.
private func wbFinishAll(_ items: [WBItem]) -> [WBItem] {
    items.map { it in
        var it = it
        guard it.kind != .fix else { return it }
        var need: [String: Int] = [:]
        for o in it.orders {
            var c: [String: Int] = [:]
            for t in o { c[t, default: 0] += 1 }
            for (k, v) in c { need[k] = max(need[k] ?? 0, v) }
        }
        var pile: [String] = []
        for o in it.orders { for t in o where pile.filter({ $0 == t }).count < need[t]! { pile.append(t) } }
        if it.kind == .hear { pile.removeAll { wbMarks.contains($0) } }
        // An explicit end mark the solution already holds is not an extra copy.
        var extra = it.traps
        for m in wbMarks where need[m] != nil { if let i = extra.firstIndex(of: m), it.kind != .join { extra.remove(at: i) } }
        if it.kind == .capitals || it.kind == .commas {
            for o in it.orders {
                let f = o[0], low = f.lowercased()
                if f != low && !wbProper.contains(f) && !pile.contains(low) && !extra.contains(low) { extra.append(low) }
            }
        }
        it.traps = extra
        it.pile = pile + extra
        return it
    }
}

/// Words that are always capitalized.
let wbProper: Set<String> = ["I", "Rome", "Paris", "London", "Ana", "Tom", "Ann", "Leo", "Mia", "Ben", "Kayla",
                             "Monday", "Sunday", "Mom"]

// MARK: - Rules for a miss

/// What a word means, for the sound-alike and apostrophe families.
let wbGloss: [String: String] = [
    "their": "*their* = belonging to them", "there": "*there* = in that place (or *there is*)",
    "they're": "*they're* = they are", "your": "*your* = belonging to you", "you're": "*you're* = you are",
    "its": "*its* = belonging to it", "it's": "*it's* = it is", "to": "*to* = toward (*to the park*)",
    "two": "*two* = 2", "too": "*too* = also", "whose": "*whose* = belonging to whom?", "who's": "*who's* = who is",
    "hear": "*hear* = with your ears", "here": "*here* = in this place", "see": "*see* = with your eyes",
    "sea": "*sea* = the ocean", "knight": "*knight* = a soldier on horseback", "night": "*night* = when it is dark",
    "rode": "*rode* = went riding", "road": "*road* = a street", "bear": "*bear* = the animal",
    "bare": "*bare* = with nothing on it", "dog's": "*dog's* = belonging to the dog", "dogs": "*dogs* = more than one dog",
    "can't": "*can't* = cannot — the ' stands for the missing letters", "cant": "*can't* needs its ' for the missing letter",
    "our": "*our* = belonging to us", "hour": "*hour* = sixty minutes",
]
let wbFamilies: [[String]] = [["their", "there", "they're"], ["your", "you're", "you"], ["its", "it's"], ["to", "two", "too"],
                              ["whose", "who's", "who"], ["hear", "here"], ["see", "sea"], ["knight", "night"], ["rode", "road"],
                              ["bear", "bare"], ["dog's", "dogs"], ["can't", "cant"], ["our", "hour"], ["i", "live"],
                              [",", ".", "?", "!"], ["and", "but", "because"]]

func wbFamily(_ a: String, _ b: String) -> Bool {
    let x = a.lowercased(), y = b.lowercased()
    if x == y { return true }
    return wbFamilies.contains { $0.contains(x) && $0.contains(y) }
}

/// The one-line rule for laying `wrong` where `right` belongs (at `pos` in the sentence).
func wbRule(wrong: String, right: String, pos: Int, item: WBItem) -> String {
    let mood: [String: String] = [".": "A telling sentence or a command ends with a *period* ( . )",
                                  "?": "A question asks — it ends with a *question mark* ( ? )",
                                  "!": "Strong feeling or a warning ends with an *exclamation point* ( ! )"]
    if wbMarks.contains(right) && wbMarks.contains(wrong) { return mood[right]! }
    if wbMarks.contains(right) { return "The sentence is done. " + mood[right]! }
    if right == "," {
        if item.kind == .join && item.rule.contains("because") { return "When the *because* part comes first, a comma follows it." }
        return item.rule.isEmpty ? rList : item.rule
    }
    if (wrong == "," || wbMarks.contains(wrong)) && !wbMarks.contains(right) {
        return item.kind == .join ? "It's ONE sentence now — no end mark in the middle." : "No mark here yet — a word comes next."
    }
    if wrong.lowercased() == right.lowercased() {
        if pos == 0 && right != right.lowercased() { return rCap }
        if wbProper.contains(right) { return right == "I" ? "*I* is always a capital." : "*\(right)* is a name — names get capitals." }
        return "Only the first word and names get capitals."
    }
    if let g = wbGloss[right.lowercased()], wbFamily(wrong, right) { return g }
    // The item's own rule only for its own trap (a wrong joining word, a wrong word in a saying).
    // Idioms: never give the saying (or its meaning) away on a miss.
    if item.kind == .idiom {
        let inIt = item.orders.contains { $0.contains(wrong) }
        if item.fixedOrder { return inIt ? "A saying keeps its exact words, in order." : "A saying keeps its exact words. *\(wrong)* isn't one of them." }
        return inIt ? "Rana needs a word that makes sense next." : "*\(wrong)* doesn't fit what the saying means."
    }
    if !item.rule.isEmpty && item.traps.contains(wrong) { return item.rule }
    if item.kind == .fix { return "That word doesn't fit here." }
    return "Rana needs a word that makes sense next."
}

/// "The dog ate *its* …" — the sentence with stones laid so far plus the fix, highlighted.
func wbSentence(_ stones: [String], mark: Int? = nil) -> String {
    var out = ""
    for (i, t) in stones.enumerated() {
        let piece = i == mark ? "*\(t)*" : t
        if i > 0 && !(t == "," || wbMarks.contains(t)) { out += " " }
        out += piece
    }
    return out
}

// MARK: - A small grammar (for the self-check)

/// Tags for every word the items use. A word may wear several. Agreement: a3 = goes with
/// he/she/it/one thing, ap = with we/you/they/many things, a1 = with I; `past` forms go with all.
private let wbLexicon: [String: Set<String>] = {
    let table = """
    D: the a an my your their its our his her this that some
    Num: two
    Poss: dog's
    P: we you she he they it this that
    a3: she he it this that \
    naps digs sings cries stops runs sits sleeps lives plays hugs has likes is was makes swims
    ap: we you they \
    swim sleep play eat love make like see need find hear feel have are were live
    a1: swim sleep play eat love make like see need find hear feel have am was live
    past: swam won spilled kept ate ran rang went played sang barked melted stayed came licked built rode lost lifted \
    cost told hit saw visited
    Po: me you it us them him her
    Np: rome paris london ana tom ann leo mia ben kayla monday sunday mom
    Person: ana tom ann leo mia ben kayla mom
    N: frog mouse apple boy cat dog bird sun baby bus duck fox moon hat balloon mat fish tree log owl cookie park nest kite \
    giraffe horse bee cake bell key door sea knight night bear coat friend beach paw bone pond tail drum \
    test piece uncle potato thumb boat box sister lesson lake minute arm leg ear secret problem day lot cup game
    Nb: friends fish frogs flies pigs bees apples cats dogs berries eggs hands hats horses beans peas plants cows ears eyes \
    bath honey mud cake fur milk bread lunch tag money weather bed time hay grass school fun snow water
    pl: friends fish frogs flies pigs bees apples cats dogs berries eggs hands hats horses beans peas plants cows ears eyes
    ms: bath honey mud cake fur milk bread lunch tag money weather bed time hay grass school fun snow water
    A: big red hot brown soft last tall fast huge bright old lame white wet best busy quiet cold heavy \
    hungry tired green easy hard sick good same different asleep long late little great loud couch
    Vi: swam won spilled kept live naps digs sings swim cries stops runs sits sleeps sleep play lives plays went played rang ran \
    walking sang barked melted stayed feel came swims
    Vw: rained
    Vwg: raining
    Vt: saw see like eat love make hugs ate has licked built need find hear rode lost lifted likes \
    played cost spilled told kept hit have won visited
    Vl: feel
    Vbt: wait climb like find hear fly wash hold have wear let see
    Vbi: swim go come look watch wait fly
    Vg: playing knocking listening working growing walking swimming talking
    Vgi: playing knocking listening working walking swimming talking
    Be: is are was were am
    Mod: can
    Do: do
    Neg: not
    Av: too again outside inside closely softly hard fast slowly here there now
    Prt: out away around
    Deg: very
    Pr: to in on at for of under after with from over
    Pra: to in on at for under after with from over
    Conj: and but so
    Sub: because when
    Intj: yes no wow oh first
    Lit: where who whose what how all as oh no there day i
    """
    var lex: [String: Set<String>] = [:]
    for line in table.replacingOccurrences(of: "\\\n", with: " ").split(separator: "\n") {
        let parts = line.split(separator: ":", maxSplits: 1)
        let tag = parts[0].trimmingCharacters(in: .whitespaces)
        for w in parts[1].split(separator: " ") {
            if tag == "past" { lex[String(w), default: []].formUnion(["a3", "ap", "a1"]) }
            else { lex[String(w), default: []].insert(tag) }
        }
    }
    return lex
}()

/// Rules: "#Tag" matches a word wearing that tag ("#Be&a3" both tags), "'word" the word itself.
/// A line with `$` stands for three: one each for a3, ap and a1 (subject–verb agreement).
private let wbRules: [String: [[String]]] = {
    let text = """
    Top = S '. | S '! | Q '? | Ex '! | Im '. | Im '! | In ', S '. | In ', S '! | In ', Q '? | In ', Im '. | In ', Im '! | Q ', #Person '? | S ', #Person '.
    In = #Intj | 'oh 'no | #Person | PP | #Sub Cl
    S = Cl | Cl ', #Conj Cl | Cl #Sub Cl
    Cl = NSa3 VPa3 | NSap VPap | NSa1 VPa1 | 'there #Be NPx Advs | 'it #Vw Advs | 'it #Be&a3 #Vwg Advs | 'it #Be&a3 #Vwg NPo Advs
    NSa3 = #P&a3 | NP3
    NSap = #P&ap | NPp
    NSa1 = 'i
    NSany = NSa3 | NSap | NSa1
    NPo = #Po | NPx
    NPx = NP3 | NPp
    NP3 = Det1 Nom3 | Det1 Nom3 PPn | NomB3 | NomB3 'for NPo | #Np
    NPp = Det NomP | Det NomP PPn | NomBP | NPc 'and NPc | NPc ', NPc ', 'and NPc
    NPc = Det1 Nom3 | Det NomP | NomB | #Np
    PPn = 'of NPo | 'for NPo
    Det = #D | #D #Poss | #Num
    Det1 = #D | #D #Poss
    Nom = Nom3 | NomP
    Nom3 = Adjs #N | Adjs #Nb&ms
    NomP = Adjs #Nb&pl
    NomB = NomB3 | NomBP
    NomB3 = Adjs #Nb&ms
    NomBP = Adjs #Nb&pl
    Adjs = | #A Adjs
    VP$ = #Vi&$ Advs | #Vi&$ #Prt Advs | #Vi&$ #Vg Advs | #Vt&$ NPo Advs | #Be&$ Pred Advs | #Be&$ #Vgi Advs | #Be&$ #Vg NPo Advs | #Mod VPb | #Mod #Neg VPb | #Vl&$ AP
    VPb = #Vbi Advs | #Vbi #Prt Advs | #Vbt NPo Advs | #Vbt NPo #Prt Advs
    Pred = AP | NPx | PP | #Av | 'all #Nb
    AP = #A | #A 'and #A | #Deg #A | 'as #A 'as NPx | #A PP
    Advs = | Adv Advs
    Adv = #Av | PPa | #Deg #Av | 'all 'day
    PPa = #Pra NPo | #Pra #Vg NPo
    PP = #Pr NPo | #Pr #Vg NPo
    Q = #Mod NSany VPb | #Do NSany VPb | #Be&a3 NSa3 Pred | #Be&ap NSap Pred | 'where #Be&a3 NSa3 | 'where #Be&ap NSap | 'who VPa3 | 'whose Nom #Be NSany | 'how #A #Be&a3 NSa3 | 'how #A #Be&ap NSap
    Ex = 'what #D Nom | 'how #A NSa3 #Be&a3 | 'how #A NSap #Be&ap | 'how #Av NSa3 #Vi&a3 | 'how #Av NSap #Vi&ap
    Im = VPb | #Do #Neg VPb
    """
    var r: [String: [[String]]] = [:]
    for line in text.split(separator: "\n") {
        let copies = line.contains("$") ? ["a3", "ap", "a1"].map { line.replacingOccurrences(of: "$", with: $0) } : [String(line)]
        for c in copies {
            let p = c.components(separatedBy: " = ")
            r[p[0].trimmingCharacters(in: .whitespaces)] = p[1].components(separatedBy: "|").map {
                $0.split(separator: " ").map(String.init)
            }
        }
    }
    return r
}()

/// Splits contractions for parsing: it's → it is.
func wbWords(_ stones: [String]) -> [String] {
    stones.flatMap { s -> [String] in
        let l = s.lowercased()
        return wbContractions[l] ?? [l]
    }
}
private let wbContractions: [String: [String]] = ["it's": ["it", "is"], "you're": ["you", "are"], "they're": ["they", "are"],
                                                  "who's": ["who", "is"], "can't": ["can", "not"], "don't": ["do", "not"]]

/// True if the grammar accepts the whole sentence (stones, end mark last).
func wbParses(_ stones: [String]) -> Bool {
    let w = wbWords(stones)
    let n = w.count
    guard n < 31 else { return false }
    let g = wbCompiled
    let tags = w.map { wbLexicon[$0] ?? [] }
    var memo = [UInt32](repeating: 0, count: g.alts.count * (n + 1))
    var done = [Bool](repeating: false, count: g.alts.count * (n + 1))
    func ends(_ s: Int, _ i: Int) -> UInt32 {
        if let t = g.terms[s] {
            guard i < n else { return 0 }
            switch t {
            case .word(let x): return w[i] == x ? 1 << UInt32(i + 1) : 0
            case .tags(let need): return need.allSatisfy { tags[i].contains($0) } ? 1 << UInt32(i + 1) : 0
            }
        }
        let k = s * (n + 1) + i
        if done[k] { return memo[k] }
        done[k] = true
        var out: UInt32 = 0
        for alt in g.alts[s] {
            var cur: UInt32 = 1 << UInt32(i)
            for sym in alt {
                var next: UInt32 = 0
                var c = cur, k2 = 0
                while c != 0 {
                    if c & 1 != 0 { next |= ends(sym, k2) }
                    c >>= 1; k2 += 1
                }
                cur = next
                if cur == 0 { break }
            }
            out |= cur
        }
        memo[k] = out
        return out
    }
    return ends(g.top, 0) & (1 << UInt32(n)) != 0
}

private enum WBTerm { case word(String), tags([String]) }
/// The rules compiled to numbers once (the self-check parses half a million orders).
private struct WBCompiled {
    var alts: [[[Int]]] = []
    var terms: [WBTerm?] = []
    var top = 0
}
private let wbCompiled: WBCompiled = {
    var g = WBCompiled()
    var index: [String: Int] = [:]
    func id(_ name: String) -> Int {
        if let i = index[name] { return i }
        let i = g.alts.count
        index[name] = i
        g.alts.append([])
        if name.hasPrefix("#") { g.terms.append(.tags(name.dropFirst().split(separator: "&").map(String.init))) }
        else if name.hasPrefix("'") { g.terms.append(.word(String(name.dropFirst()))) }
        else { g.terms.append(nil) }
        return i
    }
    for (name, alts) in wbRules {
        let me = id(name)
        let compiled = alts.map { $0.map { id($0) } }
        g.alts[me] = compiled
    }
    g.top = id("Top")
    return g
}()

/// Capitals and punctuation, apart from the grammar. Nil if fine, else what's wrong.
func wbLint(_ o: [String]) -> String? {
    guard let first = o.first, let last = o.last else { return "empty" }
    if !wbMarks.contains(last) { return "no end mark" }
    if o.dropLast().contains(where: { wbMarks.contains($0) }) { return "end mark inside" }
    if first == "," || o[max(0, o.count - 2)] == "," { return "stray comma" }
    for i in 1..<o.count where o[i] == "," && o[i - 1] == "," { return "double comma" }
    guard let c = first.first, c.isUppercase else { return "small first letter" }
    for (i, t) in o.enumerated() where t.first?.isLetter == true {
        let proper = wbProper.first { $0.lowercased() == t.lowercased() }
        if let p = proper, t != p { return "\(t) should be \(p)" }
        if i > 0 && proper == nil && t != t.lowercased() { return "capital inside: \(t)" }
        if i == 0 && t.count > 1 && t.dropFirst() != t.dropFirst().lowercased() && proper == nil { return "shouting: \(t)" }
    }
    return nil
}

func wbGood(_ o: [String]) -> Bool { wbLint(o) == nil && wbParses(o) }

// MARK: - Every sentence the bank can make (Earley parser with prefix pruning)

private struct WBEarley {
    struct Rule { let lhs: Int; let rhs: [Int] }
    struct Item: Hashable { let rule: Int; let dot: Int; let origin: Int }
    var rules: [Rule] = []
    var byLhs: [[Int]] = []
    var nullable: Set<Int> = []
    let g = wbCompiled

    init() {
        byLhs = Array(repeating: [], count: g.alts.count)
        for (s, alts) in g.alts.enumerated() where g.terms[s] == nil {
            for a in alts { byLhs[s].append(rules.count); rules.append(Rule(lhs: s, rhs: a)) }
        }
        var changed = true
        while changed {
            changed = false
            for r in rules where !nullable.contains(r.lhs) && r.rhs.allSatisfy({ nullable.contains($0) }) {
                nullable.insert(r.lhs); changed = true
            }
        }
    }

    func matches(_ s: Int, _ w: String) -> Bool {
        switch g.terms[s] {
        case .word(let x)?: return x == w
        case .tags(let need)?: guard let t = wbLexicon[w] else { return false }; return need.allSatisfy { t.contains($0) }
        case nil: return false
        }
    }

    /// Predict + complete inside one chart set.
    func close(_ set: [Item], at k: Int, chart: [[Item]]) -> [Item] {
        var out = set
        var seen = Set(set)
        var i = 0
        while i < out.count {
            let it = out[i]; i += 1
            let r = rules[it.rule]
            if it.dot < r.rhs.count {
                let s = r.rhs[it.dot]
                guard g.terms[s] == nil else { continue }
                for ri in byLhs[s] {
                    let n = Item(rule: ri, dot: 0, origin: k)
                    if seen.insert(n).inserted { out.append(n) }
                }
                if nullable.contains(s) {
                    let n = Item(rule: it.rule, dot: it.dot + 1, origin: it.origin)
                    if seen.insert(n).inserted { out.append(n) }
                }
            } else {
                let from = it.origin == k ? out : chart[it.origin]
                for p in from {
                    let pr = rules[p.rule]
                    if p.dot < pr.rhs.count && pr.rhs[p.dot] == r.lhs {
                        let n = Item(rule: p.rule, dot: p.dot + 1, origin: p.origin)
                        if seen.insert(n).inserted { out.append(n) }
                    }
                }
            }
        }
        return out
    }

    func start() -> [[Item]] {
        [close(byLhs[g.top].map { Item(rule: $0, dot: 0, origin: 0) }, at: 0, chart: [])]
    }

    /// The chart after one more word, or nil if no sentence can go on this way.
    func scan(_ chart: [[Item]], _ w: String) -> [[Item]]? {
        let k = chart.count - 1
        var next: [Item] = []
        for it in chart[k] {
            let r = rules[it.rule]
            if it.dot < r.rhs.count, g.terms[r.rhs[it.dot]] != nil, matches(r.rhs[it.dot], w) {
                next.append(Item(rule: it.rule, dot: it.dot + 1, origin: it.origin))
            }
        }
        if next.isEmpty { return nil }
        return chart + [close(next, at: k + 1, chart: chart)]
    }

    func complete(_ chart: [[Item]]) -> Bool {
        chart[chart.count - 1].contains { rules[$0.rule].lhs == g.top && $0.dot == rules[$0.rule].rhs.count && $0.origin == 0 }
    }
}

/// Every sentence (end mark last, capitals right) of at least `minLen` stones that can be laid
/// from `bank` and that the grammar accepts. Nil if the search ran past `limit` steps.
func wbAllSentences(bank: [String], minLen: Int, limit: Int = 3_000_000) -> [[String]]? {
    let e = WBEarley()
    var count: [String: Int] = [:]
    for b in bank { count[b, default: 0] += 1 }
    let kinds = Array(count.keys).sorted()
    var out: [[String]] = []
    var cur: [String] = []
    var steps = 0
    func dfs(_ chart: [[WBEarley.Item]]) {
        steps += 1
        if steps > limit { return }
        for s in kinds where count[s]! > 0 {
            // Capitals: the first stone capitalised, later ones small unless a name.
            if let f = s.first, f.isLetter {
                let proper = wbProper.contains(s)
                if cur.isEmpty { if !f.isUppercase { continue } }
                else if !proper && s != s.lowercased() { continue }
            } else if cur.isEmpty { continue }
            var ch: [[WBEarley.Item]]? = chart
            for w in wbWords([s]) { ch = ch.flatMap { e.scan($0, w) }; if ch == nil { break } }
            guard let c = ch else { continue }
            count[s]! -= 1; cur.append(s)
            if wbMarks.contains(s) {
                if cur.count >= minLen && e.complete(c) && wbLint(cur) == nil { out.append(cur) }
            } else {
                dfs(c)
            }
            cur.removeLast(); count[s]! += 1
        }
    }
    dfs(e.start())
    return steps > limit ? nil : out
}

// MARK: - The self-check

func wbSelfCheck(_ items: [WBItem]) -> [String] {
    var problems: [String] = []
    var seen = Set<String>()
    var checkedOrders = 0, provedTraps = 0, meaningTraps = 0, skipped = 0
    for it in items {
        let name = wbSentence(it.orders.first ?? it.shown)
        if !seen.insert(it.id).inserted { problems.append("duplicate: \(name)") }
        let accepted = Set(it.orders.map { $0.joined(separator: " ") })
        let rejected = Set(it.reject.map { wbSentence(wbOrders($0)[0]) })
        for o in it.orders {
            for w in wbWords(o) where wbLexicon[w] == nil && w.first?.isLetter == true { problems.append("unknown word \(w) in \(name)") }
            if let l = wbLint(o) { problems.append("lint (\(l)): \(wbSentence(o))") }
            if !wbParses(o) { problems.append("grammar rejects: \(wbSentence(o))") }
        }
        // The bank holds every stone each accepted order needs.
        var bank: [String: Int] = [:]
        for b in it.pile { bank[b, default: 0] += 1 }
        for o in it.orders {
            var c: [String: Int] = [:]
            for t in o { c[t, default: 0] += 1 }
            if it.kind == .hear { c = c.filter { !wbMarks.contains($0.key) } }
            if it.kind != .fix && !c.allSatisfy({ bank[$0.key, default: 0] >= $0.value }) { problems.append("bank short: \(wbSentence(o))") }
        }
        if it.kind == .hear && !(it.orders.count == 1 && (3...4).contains(it.orders[0].count - 1)) { problems.append("hear size: \(name)") }
        if it.kind == .fix {
            let right = it.orders[0]
            if wbGood(it.shown) { problems.append("fix: the shown sentence is fine: \(wbSentence(it.shown))") }
            for (slot, r) in it.fixes {
                if !it.pile.contains(r) { problems.append("fix: no \(r) in bank") }
                // Each mistake alone is a real mistake…
                var one = right; one[slot] = it.shown[slot]
                if wbGood(one) && !it.meaningTraps.contains(it.shown[slot]) { problems.append("fix: \(it.shown[slot]) is not wrong in \(wbSentence(one))") }
                // …and every other bank stone is wrong in that slot.
                for b in Set(it.pile) where b != r && !it.fixes.values.contains(b) {
                    var s = right; s[slot] = b
                    if wbGood(s) && !it.meaningTraps.contains(b) { problems.append("fix: bank \(b) fits slot \(slot) of \(name)") } else { provedTraps += 1 }
                }
            }
            continue
        }
        // Traps: wrong wherever they could stand in for a stone of the family.
        let solution = Set(it.orders.flatMap { $0 })
        for t in it.traps where !(solution.contains(t)) {
            var related = false
            for o in it.orders {
                for i in o.indices where wbFamily(o[i], t) {
                    related = true
                    var s = o; s[i] = t
                    if accepted.contains(s.joined(separator: " ")) { problems.append("trap \(t) is accepted in \(name)") }
                    if it.meaningTraps.contains(t) { meaningTraps += 1; continue }
                    if wbGood(s) { problems.append("trap \(t) fits: \(wbSentence(s))") } else { provedTraps += 1 }
                }
            }
            if !related && it.kind != .idiom { problems.append("trap \(t) has no twin in \(name)") }
        }
        // Every sentence the bank can make — any stones, any order, at least as long as the
        // shortest answer — that the grammar likes must be accepted or reviewed.
        if it.fixedOrder { continue }
        let minLen = it.orders.map(\.count).min() ?? 0
        let fullBank = it.kind == .hear ? it.pile + [it.orders[0].last!] : it.pile
        guard let all = wbAllSentences(bank: fullBank, minLen: minLen) else { skipped += 1; problems.append("search too big: \(name)"); continue }
        checkedOrders += all.count
        // Content words (not a/an/the) of each answer, to tell "says the same" from "leaves part out".
        let content = it.orders.map { o in o.filter { $0.first?.isLetter == true }.map { $0.lowercased() }.filter { !["a", "an", "the"].contains($0) } }
        func coversAnswer(_ a: [String]) -> Bool {
            var have: [String: Int] = [:]
            for w in a where w.first?.isLetter == true { have[w.lowercased(), default: 0] += 1 }
            return content.contains { c in
                var need: [String: Int] = [:]
                for w in c { need[w, default: 0] += 1 }
                return need.allSatisfy { have[$0.key, default: 0] >= $0.value }
            }
        }
        for a in all where a.contains(where: { it.meaningTraps.contains($0) }) { _ = a; meaningTraps += 1 }
        for a in all where !accepted.contains(a.joined(separator: " ")) && !rejected.contains(wbSentence(a))
            && !a.contains(where: { it.meaningTraps.contains($0) }) && coversAnswer(a) {
            problems.append("grammatical but not accepted: \(wbSentence(a))  [item \(name)]")
        }
        // Rejected orders really are grammatical (or the list is stale).
        for r in it.reject where !wbGood(wbOrders(r)[0]) { problems.append("stale reject: \(r)") }
    }
    for k in WBKind.allCases where !items.contains(where: { $0.kind == k }) { problems.append("no items of kind \(k)") }
    problems.append("— \(items.count) items, \(checkedOrders) grammatical sentences found in the banks, \(provedTraps) trap placements proved wrong, \(meaningTraps) wrong-by-meaning (hand-checked), \(skipped) skipped")
    return problems
}
