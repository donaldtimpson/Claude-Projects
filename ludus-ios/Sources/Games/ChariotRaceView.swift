import SwiftUI

// MARK: - Circus Maximus (Forum · History · Latin roots)
//
// A real chariot race: seven laps round the spina of the Circus Maximus against the other three
// racing teams — Rome really had four: the Reds (russata), Whites (albata), Blues (veneta) and
// Greens (prasina). The child picks a team, the magistrate drops the white cloth, and the four
// chariots burst out of the starting gates. Each lap, at the turn round the far meta, the herald
// asks a Latin-roots question and two or three gates stand across the track: steer through the
// right one for a burst of speed (you overtake the team ahead); miss, and a rival thunders past
// (the right gate lights up and the herald says why). After lap seven: the podium.
//
// Up top, the Circus from the Palatine: the four chariots circling the spina, whose seven eggs
// come down and seven dolphins turn, one per lap (the Romans' real lap counters: the eggs were put
// up in 174 BC, Agrippa added the dolphins in 33 BC), the obelisk Augustus brought from Egypt and
// the gilded metae (turning posts) at each end. Below, the driver's view down the track.
//
// What the herald asks, by `d` (tier([1, 2.3, 4.3, 6.3, 8.3])):
//   I    LATIN PICTURES: AQUA → 💧 or 🔥? (spoken; then "AQUA = water → aquarium"). As review
//        from d≈4.3 these become Latin → English: AQUA = water → aquarium / canine / solar?
//   III  ROOTS: PORT = carry — which word has PORT in it? transport / spectator
//   V    WHICH WORD MEANS "a book written by hand"? manuscript / pedestrian
//   VII  PREFIX + ROOT: TRANS · PORT — what do the parts mean? carry across / carry back / look across
//        (the parts are glossed at first; the gloss fades at d≈7.3; "which word means 'carry
//        back'?" rounds join from d≈7.8)
//   IX   FAMILIES (cent, mill, ann/enn, voc/vok, ject, rupt, struct) and FALSE FRIENDS
//        ("which is NOT from TERRA?" → terrible, from TERRERE, to frighten)
// Clock: none below d≈3.3 — the gates roll up and wait until the child steers. From 3.3 the
// gates start rolling toward the horses only after the herald has finished (generous at first:
// 14 s → 6 s by IX). Gates: 2 → 3 at d≈5.3. Both changes sit a full level away from any new
// kind of question. Every root and derivation is checked against standard etymologies (see
// `crSelfCheck` for the mechanical checks; LUDUS_SELFCHECK=1 runs it).

// MARK: Content

private struct CROpt: Hashable { let emoji: String?; let text: String }

private struct CRQ {
    let kind: Int
    let ask: String          // the small line ("WHICH WORD HAS PORT IN IT?")
    let cue: String          // the big line
    var gloss: String? = nil // a help line under the cue (prefix + root meanings)
    let say: String          // read aloud
    let answer: CROpt
    let options: [CROpt]
    let why: String          // the lesson, shown after the turn (right or wrong)
    let sayWhy: String       // spoken after a miss
    var correct: Int { options.firstIndex(of: answer) ?? 0 }

    static let empty = CRQ(kind: 0, ask: "", cue: "", say: "", answer: CROpt(emoji: nil, text: ""),
                           options: [], why: "", sayWhy: "")
}

/// Tier I — a Latin word for an everyday thing, its picture, and an English word that grew from it.
private struct CRPic { let latin: String; let emoji: String; let meaning: String; let english: String }

private let crPics: [CRPic] = [
    CRPic(latin: "AQUA", emoji: "💧", meaning: "water", english: "aquarium"),
    CRPic(latin: "SOL", emoji: "☀️", meaning: "sun", english: "solar"),
    CRPic(latin: "LUNA", emoji: "🌙", meaning: "moon", english: "lunar"),
    CRPic(latin: "MARE", emoji: "🌊", meaning: "sea", english: "marine"),
    CRPic(latin: "CANIS", emoji: "🐶", meaning: "dog", english: "canine"),
    CRPic(latin: "FELES", emoji: "🐱", meaning: "cat", english: "feline"),
    CRPic(latin: "EQUUS", emoji: "🐴", meaning: "horse", english: "equestrian"),
    CRPic(latin: "PES", emoji: "🦶", meaning: "foot", english: "pedal"),
    CRPic(latin: "MANUS", emoji: "✋", meaning: "hand", english: "manual"),
    CRPic(latin: "DENS", emoji: "🦷", meaning: "tooth", english: "dentist"),
    CRPic(latin: "STELLA", emoji: "⭐️", meaning: "star", english: "stellar"),
    CRPic(latin: "AVIS", emoji: "🐦", meaning: "bird", english: "aviary"),
    CRPic(latin: "IGNIS", emoji: "🔥", meaning: "fire", english: "ignite"),
    CRPic(latin: "TERRA", emoji: "🌍", meaning: "earth", english: "terrain"),
    CRPic(latin: "OCULUS", emoji: "👁️", meaning: "eye", english: "binoculars"),
    CRPic(latin: "CORONA", emoji: "👑", meaning: "crown", english: "coronation"),
    CRPic(latin: "NAVIS", emoji: "⛵️", meaning: "ship", english: "navy"),
    CRPic(latin: "LIBER", emoji: "📖", meaning: "book", english: "library"),
    CRPic(latin: "FLOS", emoji: "🌸", meaning: "flower", english: "floral"),
    CRPic(latin: "ARCUS", emoji: "🏹", meaning: "bow", english: "archery"),
    CRPic(latin: "PANIS", emoji: "🍞", meaning: "bread", english: "pantry"),
    CRPic(latin: "VOX", emoji: "🗣️", meaning: "voice", english: "vocal"),
    CRPic(latin: "ROTA", emoji: "🛞", meaning: "wheel", english: "rotate"),
]
/// Pictures too close to face each other (water/sea; hand/foot are fine, but sun/star blur for a 7-year-old).
private let crPicClash: [Set<String>] = [["AQUA", "MARE"], ["SOL", "STELLA"], ["TERRA", "MARE"]]

/// Tier III — a root, what it means, the Latin it comes from, and English words truly built on it.
private struct CRRoot { let key: String; let spoken: String; let spell: [String]; let meaning: String; let latin: String; let words: [String] }

private let crRoots: [CRRoot] = [
    // NB "airport/passport" are from PORTUS (harbour), not PORTARE — kept out.
    CRRoot(key: "PORT", spoken: "port", spell: ["port"], meaning: "carry", latin: "PORTARE",
           words: ["portable", "transport", "export", "import", "porter", "support", "report"]),
    CRRoot(key: "SPECT", spoken: "spect", spell: ["spect"], meaning: "look", latin: "SPECTARE",
           words: ["spectator", "inspect", "respect", "spectacles", "suspect", "spectacular"]),
    CRRoot(key: "DICT", spoken: "dict", spell: ["dict"], meaning: "say", latin: "DICERE",
           words: ["dictionary", "predict", "dictate", "contradict", "verdict"]),
    CRRoot(key: "SCRIB / SCRIPT", spoken: "scrib, or script,", spell: ["script", "scrib"], meaning: "write", latin: "SCRIBERE",
           words: ["scribble", "describe", "manuscript", "script", "subscribe", "inscription", "postscript"]),
    // NB "terrible/terrify" are from TERRERE (frighten) — the false friends at IX.
    CRRoot(key: "TERR", spoken: "terr", spell: ["terr"], meaning: "land", latin: "TERRA",
           words: ["territory", "terrain", "terrestrial", "Mediterranean", "terrace", "terrier"]),
    CRRoot(key: "MAR", spoken: "mar", spell: ["mar"], meaning: "sea", latin: "MARE",
           words: ["marine", "submarine", "maritime", "mariner", "aquamarine"]),
    // NB "pediatrician" is Greek PAIS (child) — a false friend at IX.
    CRRoot(key: "PED", spoken: "ped", spell: ["ped"], meaning: "foot", latin: "PES, PEDIS",
           words: ["pedal", "pedestrian", "centipede", "biped", "quadruped", "expedition"]),
    // NB "mansion/manor" are from MANERE (stay) — kept out of the distractors.
    CRRoot(key: "MAN", spoken: "man", spell: ["man"], meaning: "hand", latin: "MANUS",
           words: ["manual", "manuscript", "manicure", "manufacture", "manipulate"]),
]

/// Tier V — "which word means…": (word, meaning, how it's built, root key for keeping distractors apart).
private struct CRDef { let word: String; let def: String; let parts: String; let root: String }

private let crDefs: [CRDef] = [
    CRDef(word: "portable", def: "easy to carry", parts: "PORT (carry) + ABLE", root: "PORT"),
    CRDef(word: "export", def: "to send goods out of a country", parts: "EX (out) + PORT (carry)", root: "PORT"),
    CRDef(word: "aquarium", def: "a tank for keeping fish", parts: "AQUA (water) + ARIUM (a place for)", root: "AQUA"),
    CRDef(word: "aqueduct", def: "a stone channel that leads water to a city", parts: "AQUA (water) + DUCT (lead)", root: "AQUA"),
    CRDef(word: "aquatic", def: "living in water", parts: "AQUA (water)", root: "AQUA"),
    CRDef(word: "inspect", def: "to look closely at", parts: "IN (into) + SPECT (look)", root: "SPECT"),
    CRDef(word: "spectator", def: "someone who watches a show or game", parts: "SPECT (look) + ATOR (one who)", root: "SPECT"),
    CRDef(word: "spectacles", def: "glasses you look through", parts: "SPECT (look)", root: "SPECT"),
    CRDef(word: "dictate", def: "to say words for someone to write down", parts: "DICT (say)", root: "DICT"),
    CRDef(word: "predict", def: "to say what will happen before it does", parts: "PRE (before) + DICT (say)", root: "DICT"),
    CRDef(word: "dictionary", def: "a book that tells what words mean", parts: "DICTIO (a word) — a book of words", root: "DICT"),
    CRDef(word: "manuscript", def: "a book written by hand", parts: "MANU (hand) + SCRIPT (written)", root: "MAN"),
    CRDef(word: "manual", def: "done by hand, not by machine", parts: "MANU (hand)", root: "MAN"),
    CRDef(word: "inscription", def: "words carved on stone", parts: "IN (on) + SCRIPT (written)", root: "SCRIB"),
    CRDef(word: "pedestrian", def: "someone walking along the street", parts: "PED (foot) — going on foot", root: "PED"),
    CRDef(word: "pedal", def: "a lever you push with your foot", parts: "PED (foot)", root: "PED"),
    CRDef(word: "terrestrial", def: "living on land", parts: "TERR (land)", root: "TERR"),
    CRDef(word: "submarine", def: "a boat that goes under the sea", parts: "SUB (under) + MAR (sea)", root: "MAR"),
    CRDef(word: "maritime", def: "to do with ships and the sea", parts: "MAR (sea)", root: "MAR"),
    CRDef(word: "solar", def: "to do with the sun", parts: "SOL (sun)", root: "SOL"),
]
/// Meanings close enough to blur if they share a race.
private let crDefClash: [Set<String>] = [["maritime", "aquatic"], ["aquatic", "aquarium"], ["submarine", "aquatic"]]

/// Tier VII — prefix + root. `wrong` are other prefix/root combinations, none of which is this word's meaning.
private struct CRPart { let word: String; let pre: String; let preMean: String; let root: String; let rootMean: String; let literal: String; let wrong: [String] }

private let crParts: [CRPart] = [
    CRPart(word: "transport", pre: "TRANS", preMean: "across", root: "PORT", rootMean: "carry", literal: "carry across",
           wrong: ["carry back", "look across", "carry under"]),
    CRPart(word: "report", pre: "RE", preMean: "back", root: "PORT", rootMean: "carry", literal: "carry back",
           wrong: ["carry across", "look back", "carry out"]),
    CRPart(word: "deport", pre: "DE", preMean: "away", root: "PORT", rootMean: "carry", literal: "carry away",
           wrong: ["carry in", "carry back", "write away"]),
    CRPart(word: "export", pre: "EX", preMean: "out", root: "PORT", rootMean: "carry", literal: "carry out",
           wrong: ["carry in", "look out", "carry across"]),
    CRPart(word: "import", pre: "IM", preMean: "in", root: "PORT", rootMean: "carry", literal: "carry in",
           wrong: ["carry out", "say in", "carry back"]),
    CRPart(word: "inspect", pre: "IN", preMean: "into", root: "SPECT", rootMean: "look", literal: "look into",
           wrong: ["carry into", "look away", "say into"]),
    CRPart(word: "respect", pre: "RE", preMean: "back", root: "SPECT", rootMean: "look", literal: "look back at",
           wrong: ["carry back", "look across", "write back"]),
    CRPart(word: "predict", pre: "PRE", preMean: "before", root: "DICT", rootMean: "say", literal: "say before",
           wrong: ["say against", "look before", "write before"]),
    CRPart(word: "contradict", pre: "CONTRA", preMean: "against", root: "DICT", rootMean: "say", literal: "say against",
           wrong: ["say before", "write against", "carry against"]),
    CRPart(word: "subscribe", pre: "SUB", preMean: "under", root: "SCRIBE", rootMean: "write", literal: "write under",
           wrong: ["write across", "say under", "write back"]),
    CRPart(word: "describe", pre: "DE", preMean: "down", root: "SCRIBE", rootMean: "write", literal: "write down",
           wrong: ["write across", "look down", "write before"]),
    CRPart(word: "transcribe", pre: "TRANS", preMean: "across", root: "SCRIBE", rootMean: "write", literal: "write across (copy over)",
           wrong: ["carry across", "write before", "say across"]),
    CRPart(word: "submarine", pre: "SUB", preMean: "under", root: "MARINE", rootMean: "of the sea", literal: "under the sea",
           wrong: ["across the sea", "under the ground", "beside the sea"]),
    CRPart(word: "subterranean", pre: "SUB", preMean: "under", root: "TERRANEAN", rootMean: "of the earth", literal: "under the ground",
           wrong: ["across the land", "under the sea", "above the ground"]),
    CRPart(word: "transatlantic", pre: "TRANS", preMean: "across", root: "ATLANTIC", rootMean: "the Atlantic Ocean", literal: "across the Atlantic",
           wrong: ["under the Atlantic", "beside the Atlantic", "between two seas"]),
    CRPart(word: "international", pre: "INTER", preMean: "between", root: "NATIONAL", rootMean: "of a nation", literal: "between nations",
           wrong: ["inside one nation", "across the sea", "under the nation"]),
    CRPart(word: "descend", pre: "DE", preMean: "down", root: "SCEND", rootMean: "climb", literal: "climb down",
           wrong: ["climb across", "climb back", "climb up"]),
]

/// Prefix words whose literal meanings are too close to share a "which word means…" race.
private let crPartClash: [Set<String>] = [["export", "deport"], ["describe", "descend"], ["subscribe", "describe"]]

/// Tier IX — word families: (word, meaning, how it's built, family).
private struct CRFam { let word: String; let def: String; let parts: String; let family: String; let spell: [String] }

private let crFams: [CRFam] = [
    CRFam(word: "century", def: "a hundred years", parts: "CENT (CENTUM, a hundred)", family: "CENT", spell: ["cent"]),
    CRFam(word: "centipede", def: "a crawler named for its 'hundred feet'", parts: "CENTI (a hundred) + PEDE (feet)", family: "CENT", spell: ["cent"]),
    CRFam(word: "percent", def: "out of every hundred", parts: "PER (for each) + CENT (a hundred)", family: "CENT", spell: ["cent"]),
    CRFam(word: "centennial", def: "a hundredth anniversary", parts: "CENT (a hundred) + ENN (year)", family: "CENT", spell: ["cent"]),
    CRFam(word: "centurion", def: "a Roman officer who led a century of soldiers", parts: "CENT (a hundred) — a 'century' was once 100 men", family: "CENT", spell: ["cent"]),
    CRFam(word: "millennium", def: "a thousand years", parts: "MILL (MILLE, a thousand) + ENN (year)", family: "MILL", spell: ["mill"]),
    CRFam(word: "millipede", def: "a crawler named for its 'thousand feet'", parts: "MILLI (a thousand) + PEDE (feet)", family: "MILL", spell: ["mill"]),
    CRFam(word: "million", def: "a thousand thousands", parts: "MILL (a thousand), made bigger", family: "MILL", spell: ["mill"]),
    CRFam(word: "annual", def: "happening once every year", parts: "ANN (ANNUS, year)", family: "ANN", spell: ["ann", "enn"]),
    CRFam(word: "biennial", def: "happening every two years", parts: "BI (two) + ENN (year)", family: "ANN", spell: ["ann", "enn"]),
    CRFam(word: "perennial", def: "lasting year after year", parts: "PER (through) + ENN (year)", family: "ANN", spell: ["ann", "enn"]),
    CRFam(word: "vocal", def: "using the voice", parts: "VOC (VOX, voice)", family: "VOC", spell: ["voc", "vok"]),
    CRFam(word: "vocabulary", def: "all the words a person knows", parts: "VOC (call, name) — VOCABULUM, a name", family: "VOC", spell: ["voc", "vok"]),
    CRFam(word: "provoke", def: "to stir someone up — to call out their anger", parts: "PRO (forth) + VOKE (call)", family: "VOC", spell: ["voc", "vok"]),
    CRFam(word: "revoke", def: "to cancel — to call back", parts: "RE (back) + VOKE (call)", family: "VOC", spell: ["voc", "vok"]),
    CRFam(word: "advocate", def: "someone who speaks up for another", parts: "AD (to) + VOC (call) — one called to help", family: "VOC", spell: ["voc", "vok"]),
    CRFam(word: "eject", def: "to throw out", parts: "E (out) + JECT (throw)", family: "JECT", spell: ["ject"]),
    CRFam(word: "reject", def: "to refuse — to throw back", parts: "RE (back) + JECT (throw)", family: "JECT", spell: ["ject"]),
    CRFam(word: "inject", def: "to force a liquid in", parts: "IN (in) + JECT (throw)", family: "JECT", spell: ["ject"]),
    CRFam(word: "projectile", def: "something thrown or fired forward", parts: "PRO (forward) + JECT (throw)", family: "JECT", spell: ["ject"]),
    CRFam(word: "interject", def: "to throw a remark in between", parts: "INTER (between) + JECT (throw)", family: "JECT", spell: ["ject"]),
    CRFam(word: "erupt", def: "to burst out, like Vesuvius", parts: "E (out) + RUPT (break)", family: "RUPT", spell: ["rupt"]),
    CRFam(word: "interrupt", def: "to break in while someone is talking", parts: "INTER (between) + RUPT (break)", family: "RUPT", spell: ["rupt"]),
    CRFam(word: "rupture", def: "a tear or split in something", parts: "RUPT (break)", family: "RUPT", spell: ["rupt"]),
    CRFam(word: "abrupt", def: "sudden — broken off", parts: "AB (off) + RUPT (break)", family: "RUPT", spell: ["rupt"]),
    CRFam(word: "bankrupt", def: "having no money left to pay", parts: "BANK + RUPT (broken) — a 'broken bench'", family: "RUPT", spell: ["rupt"]),
    CRFam(word: "construct", def: "to build", parts: "CON (together) + STRUCT (build)", family: "STRUCT", spell: ["struct"]),
    CRFam(word: "instruct", def: "to teach", parts: "IN (in) + STRUCT (build) — to build in", family: "STRUCT", spell: ["struct"]),
    CRFam(word: "obstruct", def: "to block the way", parts: "OB (against) + STRUCT (build)", family: "STRUCT", spell: ["struct"]),
    CRFam(word: "destruction", def: "tearing something down", parts: "DE (down) + STRUCT (build) — un-building", family: "STRUCT", spell: ["struct"]),
]
/// Family meanings too close to share a race.
private let crFamClash: [Set<String>] = [["interject", "interrupt"], ["eject", "reject"], ["erupt", "rupture"], ["erupt", "eject"], ["reject", "revoke"], ["destruction", "rupture"],
                                         ["abrupt", "interrupt"], ["century", "centennial"], ["millennium", "centennial"], ["annual", "perennial"]]

/// Tier IX — false friends: a word that LOOKS as if it holds the root, but doesn't.
private struct CRFalse { let word: String; let root: String; let spoken: String; let meaning: String; let spell: [String]; let real: [String]; let from: String }

private let crFalse: [CRFalse] = [
    CRFalse(word: "terrible", root: "TERRA", spoken: "terra", meaning: "land", spell: ["terr"],
            real: ["territory", "terrain", "terrace", "Mediterranean"], from: "TERRERE, 'to frighten'"),
    CRFalse(word: "pediatrician", root: "PES", spoken: "pes", meaning: "foot", spell: ["ped"],
            real: ["pedal", "pedestrian", "centipede", "biped"], from: "Greek PAIS, 'child'"),
    CRFalse(word: "mansion", root: "MANUS", spoken: "manus", meaning: "hand", spell: ["man"],
            real: ["manual", "manuscript", "manicure"], from: "MANERE, 'to stay'"),
    CRFalse(word: "portrait", root: "PORTARE", spoken: "portare", meaning: "carry", spell: ["port"],
            real: ["portable", "transport", "export", "import"], from: "PROTRAHERE, 'to draw forth'"),
    CRFalse(word: "portion", root: "PORTARE", spoken: "portare", meaning: "carry", spell: ["port"],
            real: ["portable", "transport", "export", "import"], from: "PORTIO, 'a share'"),
    CRFalse(word: "center", root: "CENTUM", spoken: "centum", meaning: "a hundred", spell: ["cent"],
            real: ["century", "percent", "centipede"], from: "Greek KENTRON, 'a sharp point'"),
    CRFalse(word: "annoy", root: "ANNUS", spoken: "annus", meaning: "year", spell: ["ann", "enn"],
            real: ["annual", "anniversary", "perennial"], from: "IN ODIO, 'in hatred'"),
    CRFalse(word: "soldier", root: "SOL", spoken: "sol", meaning: "sun", spell: ["sol"],
            real: ["solar", "solstice", "parasol"], from: "SOLIDUS, a gold coin — a soldier's pay"),
    CRFalse(word: "market", root: "MARE", spoken: "mare", meaning: "sea", spell: ["mar"],
            real: ["marine", "submarine", "maritime"], from: "MERCATUS, 'trade'"),
    CRFalse(word: "windmill", root: "MILLE", spoken: "mille", meaning: "a thousand", spell: ["mill"],
            real: ["million", "millennium", "millipede"], from: "MOLINA, 'a mill for grinding'"),
]

/// `word` with the first spelling of the root in capitals: "transPORT".
private func crMark(_ word: String, _ spells: [String]) -> String {
    let low = word.lowercased()
    for s in spells.sorted(by: { $0.count > $1.count }) {
        if let r = low.range(of: s) {
            var out = word
            out.replaceSubrange(r, with: word[r].uppercased())
            return out
        }
    }
    return word
}

private func crPick<T>(_ pool: [T], _ n: Int) -> [T] { Array(pool.diceShuffled().prefix(max(0, n))) }

/// One question of `kind` with `n` gates. `gloss` shows the prefix/root meanings (tier VII).
private func crMake(kind: Int, n: Int, gloss: Bool, reverse: Bool, english: Bool = false, avoid: [String]) -> CRQ {
    func fresh<T>(_ pool: [T], _ key: (T) -> String) -> T {
        let ok = pool.filter { !avoid.contains(key($0)) }
        return (ok.isEmpty ? pool : ok).dicePick()!
    }
    switch kind {
    case 0:
        let p = fresh(crPics) { $0.latin }
        let clash = crPicClash.filter { $0.contains(p.latin) }.reduce(Set<String>()) { $0.union($1) }
        let wrong = crPick(crPics.filter { $0.latin != p.latin && !clash.contains($0.latin) }, n - 1)
        let name = p.latin.capitalized
        if english {
            // Review for older players: the Latin word → the English word that grew from it.
            let ans = CROpt(emoji: nil, text: p.english)
            return CRQ(kind: 0, ask: "WHICH ENGLISH WORD GREW FROM…", cue: "\(p.latin) = \(p.meaning)",
                       say: "\(name) means \(p.meaning). Which English word grew from it?",
                       answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0.english) } + [ans]).diceShuffled(),
                       why: "\(p.latin) = \(p.meaning) \(p.emoji)  → \(p.english)",
                       sayWhy: "\(name) means \(p.meaning). It gave us \(p.english).")
        }
        let ans = CROpt(emoji: p.emoji, text: p.meaning)
        let opts = (wrong.map { CROpt(emoji: $0.emoji, text: $0.meaning) } + [ans]).diceShuffled()
        return CRQ(kind: 0, ask: "WHICH PICTURE IS…", cue: p.latin, say: "\(name)! Which picture is \(name.lowercased())?",
                   answer: ans, options: opts,
                   why: "\(p.latin) = \(p.meaning) \(p.emoji)  → \(p.english)",
                   sayWhy: "\(name) means \(p.meaning). Think of \(p.english)!")
    case 1:
        let r = fresh(crRoots) { $0.key }
        let word = r.words.dicePick()!
        let pool = crRoots.filter { $0.key != r.key }.flatMap(\.words)
            .filter { w in !r.spell.contains { w.lowercased().contains($0) } && !r.words.contains(w) }
        let wrong = crPick(Array(Set(pool)), n - 1)
        let ans = CROpt(emoji: nil, text: word)
        return CRQ(kind: 1, ask: "WHICH WORD HAS \(r.key) IN IT?", cue: "\(r.key) = \(r.meaning)",
                   say: "\(r.spoken) means \(r.meaning). Which word has \(r.spoken) in it?",
                   answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0) } + [ans]).diceShuffled(),
                   why: "\(crMark(word, r.spell)) — \(r.key) = \(r.meaning) (Latin \(r.latin))",
                   sayWhy: "\(word) has \(r.spoken) in it. \(r.spoken) means \(r.meaning).")
    case 2:
        let a = fresh(crDefs) { $0.word }
        let clash = crDefClash.filter { $0.contains(a.word) }.reduce(Set<String>()) { $0.union($1) }
        let wrong = crPick(crDefs.filter { $0.root != a.root && !clash.contains($0.word) }, n - 1)
        let ans = CROpt(emoji: nil, text: a.word)
        return CRQ(kind: 2, ask: "WHICH WORD MEANS…", cue: "“\(a.def)”", say: "Which word means: \(a.def)?",
                   answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0.word) } + [ans]).diceShuffled(),
                   why: "\(a.word.uppercased()): \(a.parts)",
                   sayWhy: "\(a.word) means \(a.def).")
    case 3:
        let p = fresh(crParts) { $0.word }
        let why = "\(p.word.uppercased()) = \(p.pre) (\(p.preMean)) + \(p.root) (\(p.rootMean)): \(p.literal)"
        let sayWhy = "\(p.pre.lowercased()) means \(p.preMean), \(p.root.lowercased()) means \(p.rootMean). \(p.word): \(p.literal)."
        if reverse {
            // "Which word means 'carry back'?" — answered by knowing the prefix. Same-root words first.
            let clash = crPartClash.filter { $0.contains(p.word) }.reduce(Set<String>()) { $0.union($1) }
            let others = crParts.filter { $0.word != p.word && $0.literal != p.literal && !clash.contains($0.word) }
            let same = others.filter { $0.root == p.root }.diceShuffled()
            let rest = others.filter { $0.root != p.root }.diceShuffled()
            let wrong = Array((same + rest).prefix(n - 1))
            let ans = CROpt(emoji: nil, text: p.word)
            return CRQ(kind: 3, ask: "WHICH WORD MEANS…", cue: "“\(p.literal)”", say: "Which word means \(p.literal)?",
                       answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0.word) } + [ans]).diceShuffled(),
                       why: why, sayWhy: sayWhy)
        }
        let ans = CROpt(emoji: nil, text: p.literal)
        let wrong = crPick(p.wrong, n - 1)
        return CRQ(kind: 3, ask: "WHAT DOES IT MEAN, PART BY PART?", cue: "\(p.pre) · \(p.root)",
                   gloss: gloss ? "\(p.pre) = \(p.preMean)  ·  \(p.root) = \(p.rootMean)" : nil,
                   say: gloss ? "\(p.word). \(p.pre.lowercased()) means \(p.preMean), \(p.root.lowercased()) means \(p.rootMean). So \(p.word) means?"
                              : "\(p.word). What do its parts mean?",
                   answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0) } + [ans]).diceShuffled(),
                   why: why, sayWhy: sayWhy)
    default:
        if LudusDice.coin() {
            let f = fresh(crFalse) { $0.word }
            let real = crPick(f.real, n - 1)
            let ans = CROpt(emoji: nil, text: f.word)
            return CRQ(kind: 4, ask: "WHICH ONE IS NOT FROM…", cue: "\(f.root) = \(f.meaning)",
                       say: "Careful! Which word does not come from \(f.spoken), \(f.meaning)?",
                       answer: ans, options: (real.map { CROpt(emoji: nil, text: $0) } + [ans]).diceShuffled(),
                       why: "\(f.word.uppercased()) comes from \(f.from) — not \(f.root)!",
                       sayWhy: "\(f.word) only looks like it. It comes from \(f.from.replacingOccurrences(of: "'", with: "").lowercased()).")
        }
        let a = fresh(crFams) { $0.word }
        let clash = crFamClash.filter { $0.contains(a.word) }.reduce(Set<String>()) { $0.union($1) }
        let others = crFams.filter { $0.word != a.word && $0.def != a.def && !clash.contains($0.word) }
        // Same family first — eject / reject / inject is the real test.
        let wrong = Array((others.filter { $0.family == a.family }.diceShuffled() + others.filter { $0.family != a.family }.diceShuffled()).prefix(n - 1))
        let ans = CROpt(emoji: nil, text: a.word)
        return CRQ(kind: 4, ask: "WHICH WORD MEANS…", cue: "“\(a.def)”", say: "Which word means: \(a.def)?",
                   answer: ans, options: (wrong.map { CROpt(emoji: nil, text: $0.word) } + [ans]).diceShuffled(),
                   why: "\(crMark(a.word, a.spell)): \(a.parts)",
                   sayWhy: "\(a.word) means \(a.def).")
    }
}

/// LUDUS_SELFCHECK: brute-checks the data and thousands of generated questions.
private func crSelfCheck() {
    var problems: [String] = []
    func check(_ ok: Bool, _ msg: @autoclosure () -> String) { if !ok { problems.append(msg()) } }
    // Data.
    check(Set(crPics.map(\.latin)).count == crPics.count, "duplicate Latin picture word")
    check(Set(crPics.map(\.emoji)).count == crPics.count, "duplicate picture")
    check(Set(crPics.map(\.meaning)).count == crPics.count, "duplicate picture meaning")
    for r in crRoots { for w in r.words { check(r.spell.contains { w.lowercased().contains($0) }, "root \(r.key): \(w) lacks the root") } }
    check(Set(crDefs.map(\.def)).count == crDefs.count, "duplicate definition")
    check(Set(crFams.map(\.def)).count == crFams.count, "duplicate family meaning")
    for f in crFams { check(f.spell.contains { f.word.lowercased().contains($0) }, "family \(f.family): \(f.word) lacks the root") }
    for p in crParts {
        check(p.word.uppercased().hasPrefix(p.pre), "\(p.word) doesn't start with \(p.pre)")
        check(p.wrong.count >= 2 && !p.wrong.contains(p.literal) && Set(p.wrong).count == p.wrong.count, "\(p.word): bad wrong meanings")
    }
    check(Set(crParts.map(\.literal)).count == crParts.count, "two prefix words share a literal meaning")
    for f in crFalse {
        check(!f.real.contains(f.word), "\(f.word) listed as its own family")
        for w in f.real { check(f.spell.contains { w.lowercased().contains($0) }, "false-friend family \(f.root): \(w) lacks the root") }
        check(f.spell.contains { f.word.lowercased().contains($0) }, "false friend \(f.word) doesn't even look like \(f.root)")
    }
    // Generated questions.
    for kind in 0...4 {
        for n in 2...3 {
            for i in 0..<600 {
                let q = crMake(kind: kind, n: n, gloss: i.isMultiple(of: 2), reverse: i % 3 == 0, english: i % 4 == 1, avoid: [])
                let tag = "k\(kind) n\(n) \(q.cue)"
                check(q.options.count == n, "\(tag): \(q.options.count) options")
                check(Set(q.options.map(\.text)).count == q.options.count, "\(tag): repeated option")
                check(q.options.contains(q.answer), "\(tag): answer missing")
                if kind == 1, let r = crRoots.first(where: { q.ask.contains($0.key) }) {
                    for o in q.options where o != q.answer {
                        check(!r.spell.contains { o.text.lowercased().contains($0) }, "\(tag): distractor \(o.text) holds the root")
                    }
                }
                if kind == 2 || kind == 4, q.cue.hasPrefix("“") {
                    let defs = crDefs.map { ($0.word, $0.def) } + crFams.map { ($0.word, $0.def) }
                    let d = String(q.cue.dropFirst().dropLast())
                    let fits = q.options.filter { o in defs.contains { $0.0 == o.text && $0.1 == d } }
                    check(fits.count == 1 && fits.first == q.answer, "\(tag): \(fits.count) options fit")
                }
                if kind == 3, q.cue.hasPrefix("“") {
                    let lit = String(q.cue.dropFirst().dropLast())
                    let fits = q.options.filter { o in crParts.contains { $0.word == o.text && $0.literal == lit } }
                    check(fits.count == 1 && fits.first == q.answer, "\(tag): \(fits.count) words fit")
                }
                if kind == 4, q.ask.hasPrefix("WHICH ONE IS NOT"), let f = crFalse.first(where: { $0.word == q.answer.text }) {
                    for o in q.options where o != q.answer { check(f.real.contains(o.text), "\(tag): \(o.text) not in family") }
                }
            }
        }
    }
    print("CHARIOT SELFCHECK: \(problems.isEmpty ? "OK" : "\(problems.count) problems — " + Set(problems).prefix(8).joined(separator: " | "))")
    fflush(stdout)
}

/// The four racing teams of the Circus.
/// Colour-blind safe: the four colours step in lightness (≥ ΔE 32 apart under deutan / protan
/// simulation) and each team card wears its house pattern (red stripes, blue dots, green chevrons).
private struct CRTeam { let name: String; let latin: String; let hex: UInt; let ink: UInt; let pattern: SwatchPattern }
private let crTeams: [CRTeam] = [
    CRTeam(name: "Reds", latin: "RUSSATA", hex: CVDSafe.red, ink: 0xffffff, pattern: .stripes),
    CRTeam(name: "Whites", latin: "ALBATA", hex: 0xf3eee2, ink: Lu.inkDark, pattern: .plain),
    CRTeam(name: "Blues", latin: "VENETA", hex: CVDSafe.blue, ink: 0xffffff, pattern: .dots),
    CRTeam(name: "Greens", latin: "PRASINA", hex: 0x3fa87e, ink: 0xffffff, pattern: .chevrons),
]
/// Gate colours (not team colours — the teams are the rivals).
private let crGateHex: [UInt] = [0x7b4fa8, 0xc9782a, 0x23847f]
private let crPlaces = ["1st", "2nd", "3rd", "4th"]

/// A value easing from `from` to `to` over `dur` seconds from `start`.
private struct CRMove {
    var from: Double, to: Double, start: Date, dur: Double
    func at(_ t: Date) -> Double {
        let f = max(0, min(1, t.timeIntervalSince(start) / max(0.01, dur)))
        let e = f < 0.5 ? 2 * f * f : 1 - pow(-2 * f + 2, 2) / 2
        return from + (to - from) * e
    }
    static func still(_ v: Double) -> CRMove { CRMove(from: v, to: v, start: .distantPast, dur: 1) }
}

// MARK: Model

@MainActor
private final class CircusModel: ArcadeModel {
    enum Stage: Equatable { case pickTeam, starting, asking, charging, result, podium }
    static let laps = 7
    static let waitD = 0.40          // where the gates stand while the child decides
    static let gap = 0.045           // laps between chariots in the overview

    @Published var stage: Stage = .pickTeam
    @Published var team = 2
    @Published var order: [Int] = [0, 1, 3, 2]   // teams, leader first
    @Published var lap = 0                       // laps done (eggs down, dolphins turned)
    @Published var q = CRQ.empty
    @Published var lanes = 2
    @Published var lane: Double = 0.5
    @Published var picked: Int?
    @Published var lastRight = false
    @Published var news = ""
    @Published var roundNo = 0
    @Published var raceNo = 0
    @Published var goAt = Date.distantFuture
    @Published var off = false          // the cloth has dropped
    var podiumAt = Date.distantPast
    @Published var clockStart = Date.distantFuture
    @Published var bonus = 0
    /// Bumps on each overtake (ours: dust + a camera lurch forward) and each time we're passed.
    @Published var overtakes = 0
    @Published var passedBy = 0
    /// The track view's frame in the shell's space (the view reports it), for the burst point.
    var trackFrame: CGRect = .zero
    var timed = false
    var travel = 14.0
    var gateFrom = Date.distantPast
    var chargeStart = Date.distantPast
    var chargeFrom = waitD
    var resultAt = Date.distantPast
    var track: [Int: CRMove] = [:]     // overview: each team's distance round the circus, in laps
    var lateral: [Int: Double] = [:]   // overview: inside → outside
    var depth: [Int: CRMove] = [:]     // driver's view: each rival's depth (1 far … 0 beside us, < 0 behind)
    private var recent: [String] = []
    private var freshRun = false

    init() {
        super.init(key: GameID.chariot.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { crSelfCheck() } }
        #endif
    }

    override func begin(level start: Int? = nil) {
        freshRun = true
        super.begin(level: start)
    }

    override func onBegin() {
        if freshRun || raceNo == 0 {
            freshRun = false
            stage = .pickTeam
            raceNo = 0
            placeAtGates()
            LibraryVoice.say("Pick your team!")
            return
        }
        // Back from a pause: the same lap, a fresh question.
        switch stage {
        case .pickTeam, .podium: break
        case .starting: startRace()
        case .result:
            // The turn was already decided (a laurel moment or a pause landed on it): move on.
            lap += 1
            if lap >= Self.laps { finishRace() } else { retarget(dur: 0.3, anchor: anchor(lap)); next() }
        default: retarget(dur: 0.3, anchor: anchor(lap)); next()
        }
    }

    var myRank: Int { order.firstIndex(of: team) ?? 3 }
    func name(_ t: Int) -> String { crTeams[t].name }

    /// Where the leader stands when the herald calls lap `k`'s turn (just before the far meta).
    func anchor(_ k: Int) -> Double { k >= Self.laps ? Double(Self.laps) + 0.14 : Double(k) + 0.30 }

    private func placeAtGates() {
        for t in 0..<4 {
            track[t] = .still(-0.035)
            lateral[t] = Double(t)
            depth[t] = .still(-0.5)
        }
    }

    // MARK: Race flow

    func pick(team t: Int) {
        guard phase == .playing, stage == .pickTeam else { return }
        team = t
        Haptics.tap(0.6); Sfx.play(.pop)
        startRace()
    }

    func startRace() {
        raceNo += 1
        lap = 0
        news = ""
        order = [0, 1, 2, 3].filter { $0 != team }.diceShuffled() + [team]   // from the back of the field
        for (i, t) in order.enumerated() { lateral[t] = Double(i); track[t] = .still(-0.035) }
        let now = Date()
        for t in order where t != team { depth[t] = .still(-0.5) }
        stage = .starting
        off = false
        goAt = now.addingTimeInterval(2.2)
        LibraryVoice.say("The magistrate drops the white cloth. Go, \(name(team))!")
        let n = raceNo
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { [weak self] in
            guard let self, self.phase == .playing, self.raceNo == n, self.stage == .starting else { return }
            Sfx.play(.whoosh, volume: 0.7); Haptics.tap(0.8)
            self.off = true
            self.retarget(dur: 2.4, anchor: self.anchor(0))
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.6) { [weak self] in
                guard let self, self.phase == .playing, self.raceNo == n, self.stage == .starting else { return }
                self.next()
            }
        }
    }

    func next() {
        roundNo += 1
        lanes = d >= 5.3 ? 3 : 2
        let kind = tier([1, 2.3, 4.3, 6.3, 8.3])
        q = crMake(kind: kind, n: lanes, gloss: d < 7.3, reverse: chance(0.5, from: 7.8, to: 8.8), english: d >= 4.3, avoid: recent)
        recent = Array((recent + [q.answer.text]).suffix(8))
        picked = nil
        lane = Double(lanes - 1) / 2
        lastRight = false
        news = ""
        stage = .asking
        gateFrom = Date()
        clockStart = .distantFuture
        timed = d >= 3.3
        travel = paced(ramp(14, 6, from: 3.3, to: 9) + (q.kind >= 2 ? ramp(3, 2, from: 4, to: 9) : 0))   // relaxed timing: 1.5×
        let n = roundNo
        LibraryVoice.say(q.say) { [weak self] in
            guard let self, self.roundNo == n, self.phase == .playing, self.stage == .asking else { return }
            self.heardFor = n
            guard self.timed else { return }
            self.clockStart = Date().addingTimeInterval(0.15)
            forumAfter(self, self.travel + 0.15, round: { $0.roundNo }) { m in
                if m.stage == .asking { m.resolve() }
            }
        }
    }

    /// The gates' depth now (1 far … 0 at the horses).
    func gateD(_ t: Date) -> Double {
        switch stage {
        case .asking:
            if t >= clockStart { return Self.waitD * (1 - min(1, t.timeIntervalSince(clockStart) / travel)) }
            let f = min(1, max(0, t.timeIntervalSince(gateFrom) / 0.9))
            return 1 - (1 - Self.waitD) * (1 - pow(1 - f, 3))
        case .charging:
            return chargeFrom * (1 - min(1, t.timeIntervalSince(chargeStart) / 0.45))
        default: return 1
        }
    }

    /// Steer without committing (dragging on the track).
    func steer(to l: Double) {
        guard phase == .playing, stage == .asking else { return }
        let before = Int(lane.rounded())
        lane = max(0, min(Double(lanes - 1), l))
        if Int(lane.rounded()) != before { Haptics.light() }
    }

    /// Commit to gate `i`: the chariot swings into its lane and charges through.
    func choose(_ i: Int) {
        guard phase == .playing, stage == .asking, i >= 0, i < lanes else { return }
        let now = Date()
        guard now.timeIntervalSince(gateFrom) > 0.5 else { return }
        chargeFrom = gateD(now)
        chargeStart = now
        picked = i
        stage = .charging
        withAnimation(.spring(response: 0.32, dampingFraction: 0.75)) { lane = Double(i) }
        Sfx.play(.whoosh, volume: 0.5); Haptics.light()
        forumAfter(self, 0.45, round: { $0.roundNo }) { $0.resolve() }
    }

    func resolve() {
        guard phase == .playing, stage == .asking || stage == .charging else { return }
        let ok = picked == q.correct
        lastRight = ok
        stage = .result
        resultAt = Date()
        let me = myRank
        if ok {
            if me > 0 {
                let passed = order[me - 1]
                order.swapAt(me - 1, me)
                news = "You pass the \(name(passed))!"
                Sfx.play(.gallop)
                withAnimation(.easeOut(duration: 0.45)) { overtakes += 1 }
            } else {
                news = "Clean turn — you pull away!"
                Sfx.play(.cheer, volume: 0.8)
            }
            if trackFrame.width > 0, let i = picked {
                // Where our chariot is: in the lane just taken, near the bottom of the track.
                let w = trackFrame.width
                let off = (CGFloat(i) - CGFloat(lanes - 1) / 2) * (w * 0.8 / CGFloat(max(2, lanes)))
                burst(at: CGPoint(x: trackFrame.minX + w / 2 + 14 + off, y: trackFrame.maxY - 80))
            }
            hit()
            retarget(dur: 1.5, anchor: anchor(lap + 1))
            forumAfter(self, 2.1, round: { $0.roundNo }) { $0.afterTurn() }
        } else {
            if me < 3 {
                let by = order[me + 1]
                order.swapAt(me, me + 1)
                news = "The \(name(by)) pass you!"
                Sfx.play(.groan, volume: 0.8)
                Sfx.play(.gallop, volume: 0.6)
                passedBy += 1
            } else {
                news = picked == nil ? "Too slow at the turn!" : "You swing wide at the turn!"
            }
            Sfx.play(.thud)
            retarget(dur: 1.8, anchor: anchor(lap + 1))
            let last = miss(delay: 3.0)
            if !last {
                let n = roundNo
                let shown = Date()
                LibraryVoice.say(q.sayWhy) { [weak self] in
                    guard let self, self.roundNo == n else { return }
                    // At least 2.6 s on the right answer, then a beat after the herald.
                    let wait = max(0.7, 2.6 - Date().timeIntervalSince(shown))
                    forumAfter(self, wait, round: { $0.roundNo }) { m in if m.stage == .result { m.afterTurn() } }
                }
            }
        }
    }

    private func afterTurn() {
        guard stage == .result else { return }
        lap += 1
        if lap >= Self.laps { finishRace() } else { next() }
    }

    private func finishRace() {
        stage = .podium
        podiumAt = Date()
        let place = myRank
        bonus = [10, 5, 2, 0][place]
        score += bonus
        Sfx.play(place == 0 ? .sparkle : .pop)
        if place == 0 { Haptics.success() }
        LibraryVoice.say(place == 0 ? "The \(name(team)) win the race!" : "The \(name(team)) come \(["first", "second", "third", "fourth"][place]).")
    }

    func nextRace() {
        guard phase == .playing, stage == .podium else { return }
        Haptics.tap(0.5)
        startRace()
    }

    /// Everyone heads for `anchor` (the leader there, the rest strung out behind in race order);
    /// in the driver's view, the teams ahead pull away in front and the one just behind is at our wheel.
    func retarget(dur: Double, anchor a: Double) {
        let now = Date()
        let me = myRank
        for (r, t) in order.enumerated() {
            let cur = track[t]?.at(now) ?? a
            track[t] = CRMove(from: cur, to: a - Self.gap * Double(r), start: now, dur: dur)
            guard t != team else { continue }
            let target: Double = r < me ? 0.58 + 0.13 * Double(me - 1 - r) : (r == me + 1 ? -0.07 : -0.6)
            let curD = depth[t]?.at(now) ?? target
            depth[t] = CRMove(from: curD, to: target, start: now, dur: dur)
        }
    }

    /// The question the herald has finished reading (the autoplayer answers only after it).
    private var heardFor = -1
    override var botReady: Bool { stage != .asking || heardFor == roundNo }
    override func botAct(correct ok: Bool) {
        switch stage {
        case .pickTeam: pick(team: LudusDice.botInt(0..<4))
        case .podium: if Date().timeIntervalSince(podiumAt) > 5 { nextRace() }
        case .asking:
            let wrong = (0..<lanes).filter { $0 != q.correct }
            choose(ok ? q.correct : (wrong.botPick() ?? q.correct))
        default: break
        }
    }
}

// MARK: View

struct ChariotRaceView: View {
    let onClose: () -> Void
    @StateObject private var model = CircusModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.chariot.spec!, accent: Lu.gold,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { CRStands(paused: model.phase != .playing) }) {
            CRPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct CRPlay: View {
    @ObservedObject var model: CircusModel

    var body: some View {
        ZStack {
            VStack(spacing: 8) {
                HUDSpace(56)
                CROverview(model: model)
                    .frame(height: 158)
                    .padding(.horizontal, 10)
                CRHerald(model: model)
                    .padding(.horizontal, 12)
                    .opacity(model.stage == .pickTeam || model.stage == .podium ? 0 : 1)
                CRBoards(model: model)
                    .padding(.horizontal, 12)
                    .frame(height: 70)
                GeometryReader { g in CRTrack(model: model, size: g.size) }
            }
            if model.stage == .pickTeam {
                CRTeamPick(model: model).transition(.opacity)
            }
            if model.stage == .podium {
                CRPodium(model: model).transition(.scale(scale: 0.85).combined(with: .opacity))
            }
        }
        .animation(.easeOut(duration: 0.25), value: model.stage)
    }
}

// MARK: The Circus from above

/// The whole Circus Maximus from the Palatine: the stands, the sand, the spina with its obelisk,
/// eggs and dolphins, the metae at each end, the starting gates — and the four chariots racing
/// round, anticlockwise (the spina on the drivers' left), as the Romans raced.
private struct CROverview: View {
    @ObservedObject var model: CircusModel

    @State private var crowd = CRCrowd()

    var body: some View {
        // The stands, the sand, the gates and the spina are drawn once (again only when a lap
        // turns an egg and a dolphin); a 30 Hz layer on top moves the chariots and the few fans
        // jumping up at that moment.
        ZStack {
            CRCircusGround(lap: model.lap, crowd: crowd).equatable()
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
                Canvas { ctx, size in drawLive(ctx, size, tl.date) }
            }
        }
        .overlay(alignment: .topLeading) { lapBadge.padding(8) }
        .overlay(alignment: .topTrailing) { placeBadge.padding(8) }
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: Lu.goldLine), lineWidth: 2.5))
        // The drop shadow hangs off a static backing card, so the moving picture above never
        // makes the render server recompute it.
        .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: 0xb49468))
            .shadow(color: .black.opacity(0.35), radius: 6, y: 3))
    }

    private var lapBadge: some View {
        let shown = min(CircusModel.laps, model.lap + (model.stage == .podium ? 0 : 1))
        return HStack(spacing: 4) {
            Text("LAP").font(luFont(12, .heavy)).tracking(1)
            Text("\(shown)").font(luFont(18, .black))
            Text("/ 7").font(luFont(13, .heavy))
        }
        .foregroundStyle(Color(hex: Lu.ink))
        .padding(.horizontal, 9).padding(.vertical, 3)
        .background(Capsule().fill(Color.black.opacity(0.55)))
        .opacity(model.stage == .pickTeam ? 0 : 1)
    }

    private var placeBadge: some View {
        let t = crTeams[model.team]
        return HStack(spacing: 5) {
            Circle().fill(Color(hex: t.hex)).frame(width: 12, height: 12)
                .overlay(Circle().stroke(.white, lineWidth: 1.5))
            Text(crPlaces[model.myRank]).font(luFont(18, .black))
        }
        .foregroundStyle(Color(hex: Lu.ink))
        .padding(.horizontal, 9).padding(.vertical, 3)
        .background(Capsule().fill(Color.black.opacity(0.55)))
        .opacity(model.stage == .pickTeam ? 0 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: model.myRank)
    }

    /// The loop the chariots run: straights along top and bottom, a turn round each meta.
    struct Loop {
        let cx: CGFloat, cy: CGFloat, a: CGFloat, r: CGFloat
        /// Point and heading at distance `s` (laps; 0 = the bottom straight's left end) and `off` outward.
        func point(_ s: Double, off: CGFloat) -> (CGPoint, Double) {
            let len = 2 * a + 2 * .pi * r
            var u = CGFloat(s - floor(s)) * len
            let rr = r + off
            if u < a { return (CGPoint(x: cx - a / 2 + u, y: cy + rr), 0) }
            u -= a
            if u < .pi * r {
                let th = Double(u / r)         // 0 → π, bottom → top round the right end
                return (CGPoint(x: cx + a / 2 + rr * CGFloat(sin(th)), y: cy + rr * CGFloat(cos(th))), -th)
            }
            u -= .pi * r
            if u < a { return (CGPoint(x: cx + a / 2 - u, y: cy - rr), -.pi) }
            u -= a
            let th = Double(u / r)
            return (CGPoint(x: cx - a / 2 - rr * CGFloat(sin(th)), y: cy - rr * CGFloat(cos(th))), -.pi - th)
        }
    }

    /// The track's geometry for a frame of this size (shared by the still ground and the live layer).
    static func geometry(_ size: CGSize) -> (pad: CGFloat, r: CGFloat, loop: Loop) {
        let w = size.width, h = size.height
        let pad: CGFloat = 16
        let r = (h - 2 * pad) / 2 - 2
        return (pad, r, Loop(cx: w / 2 + 8, cy: h / 2 + 2, a: w - 2 * pad - 2 * r - 40, r: r * 0.62))
    }

    /// Everything that stays still: the stands with the crowd at rest, the arena, ruts, gates,
    /// finish line and the spina (its eggs and dolphins showing `done` laps).
    static func drawGround(_ ctx: GraphicsContext, _ size: CGSize, done: Int, crowd: CRCrowd) {
        let w = size.width, h = size.height
        // The stands, packed with a crowd in the four colours.
        ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(hex: 0xb49468)))
        let (pad, r, loop) = geometry(size)
        let arena = Path { p in
            let left = pad + 14, right = w - pad
            p.move(to: CGPoint(x: left, y: loop.cy - r))
            p.addLine(to: CGPoint(x: right - r, y: loop.cy - r))
            p.addArc(center: CGPoint(x: right - r, y: loop.cy), radius: r, startAngle: .degrees(-90), endAngle: .degrees(90), clockwise: false)
            p.addLine(to: CGPoint(x: left, y: loop.cy + r))
            p.closeSubpath()
        }
        let cTop = loop.cy - r, cH = 2 * r
        crowd.prepare(size, arena: arena, gates: CGRect(x: pad, y: cTop, width: 14, height: cH))
        for (c, path) in crowd.restPaths { ctx.fill(path, with: .color(c)) }
        // The arena floor: flat at the starting-gate end (left), round at the far end (right).
        ctx.fill(arena, with: .linearGradient(Gradient(colors: [Color(hex: 0xead09a), Color(hex: 0xd7b475)]),
                                              startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: 0, y: h)))
        ctx.stroke(arena, with: .color(Color(hex: 0xf6eedc)), lineWidth: 3)
        // Wheel ruts round the loop.
        for off in [-10.0, 0.0, 10.0] {
            var rut = Path()
            for i in 0...80 {
                let (p, _) = loop.point(Double(i) / 80, off: CGFloat(off))
                if i == 0 { rut.move(to: p) } else { rut.addLine(to: p) }
            }
            ctx.stroke(rut, with: .color(Color(hex: 0xb8925a).opacity(0.35)), lineWidth: 1)
        }
        // The starting gates (carceres): twelve arches across the flat end.
        ctx.fill(Path(CGRect(x: pad, y: cTop, width: 14, height: cH)), with: .color(Color(hex: 0xe9dfca)))
        for i in 0..<12 {
            let y = cTop + 2 + CGFloat(i) * (cH - 4) / 12
            ctx.fill(Path(roundedRect: CGRect(x: pad + 6, y: y + 1, width: 8, height: (cH - 4) / 12 - 2), cornerRadius: 2),
                     with: .color(Color(hex: 0x6a4a2a)))
        }
        // The finish line, chalked across the bottom straight.
        let (fp, _) = loop.point(0.14, off: 0)
        ctx.fill(Path(CGRect(x: fp.x - 1.5, y: loop.cy + loop.r - 16, width: 3, height: r - loop.r + 14)), with: .color(.white.opacity(0.9)))
        drawSpina(ctx, loop: loop, done: done)
    }

    /// The moving part, 30 times a second: the fans jumping up right now, and the chariots.
    private func drawLive(_ ctx: GraphicsContext, _ size: CGSize, _ now: Date) {
        let t = now.timeIntervalSinceReferenceDate
        // A jumping fan: cover the seat with the stands' colour, draw the fan 1.5 pt higher (the
        // same dot the ground drew, lifted, as the all-in-one frame used to draw it).
        if crowd.size == size {
            let stand = Color(hex: 0xb49468)
            for d in crowd.open where sin(t * 5 + Double(d.k)) > 0.92 {
                ctx.fill(Path(ellipseIn: d.rect.insetBy(dx: -0.6, dy: -0.6)), with: .color(stand))
                ctx.fill(Path(ellipseIn: d.rect.offsetBy(dx: 0, dy: -1.5)), with: .color(crowd.colors[d.c]))
            }
        }
        let (pad, _, loop) = Self.geometry(size)
        // The chariots, back to front so the nearer don't hide under the farther.
        let teams = model.order.sorted { (model.track[$0]?.at(now) ?? 0) < (model.track[$1]?.at(now) ?? 0) }
        for tm in teams {
            let s = model.track[tm]?.at(now) ?? 0
            let off = CGFloat((model.lateral[tm] ?? 0) - 1.5) * 6.5
            var (p, head) = loop.point(s, off: off)
            if s < 0 {
                // Still coming out of the starting gates: slide from the stall onto the track.
                let g = CGPoint(x: pad + 22, y: loop.cy + CGFloat((model.lateral[tm] ?? 0) - 1.5) * 13)
                let f = CGFloat(max(0, min(1, (s + 0.035) / 0.035)))
                p = CGPoint(x: g.x + (p.x - g.x) * f, y: g.y + (loop.point(0, off: off).0.y - g.y) * f); head = 0
            }
            drawMini(ctx, at: p, heading: head, team: tm, me: tm == model.team, t: t)
        }
    }

    /// The spina: obelisk in the middle, seven eggs (left) and seven dolphins (right) — one egg
    /// comes down and one dolphin turns each lap — and three gilded cones (the metae) at each end.
    private static func drawSpina(_ ctx: GraphicsContext, loop: Loop, done: Int) {
        let x0 = loop.cx - loop.a / 2 - 6, x1 = loop.cx + loop.a / 2 + 6
        let sp = CGRect(x: x0, y: loop.cy - 8, width: x1 - x0, height: 16)
        ctx.fill(Path(roundedRect: sp.offsetBy(dx: 0, dy: 2), cornerRadius: 4), with: .color(.black.opacity(0.25)))
        ctx.fill(Path(roundedRect: sp, cornerRadius: 4), with: .color(Color(hex: 0xf1e9d8)))
        ctx.stroke(Path(roundedRect: sp, cornerRadius: 4), with: .color(Color(hex: 0x9c8a6a)), lineWidth: 1)
        // Water channel down the middle (the euripus).
        ctx.fill(Path(CGRect(x: x0 + 18, y: loop.cy - 1.5, width: x1 - x0 - 36, height: 3)), with: .color(Color(hex: 0x6fb3d6).opacity(0.8)))
        let span = (x1 - x0) / 2 - 34
        // Eggs (left half).
        for i in 0..<7 {
            let x = x0 + 22 + CGFloat(i) * span / 7 + span / 14
            let down = i < done
            let egg = CGRect(x: x - 3.2, y: loop.cy - 7.5 + (down ? 4 : 0), width: 6.4, height: down ? 4 : 8)
            ctx.fill(Path(ellipseIn: egg), with: .color(down ? Color(hex: 0x9c8a6a).opacity(0.5) : Color(hex: 0xf7d36a)))
            if !down { ctx.stroke(Path(ellipseIn: egg), with: .color(Color(hex: 0x8a6a1a)), lineWidth: 0.8) }
        }
        // Dolphins (right half) — the ones already turned face the other way.
        let dolphin = ctx.resolve(Text("🐬").font(.system(size: 9)))
        for i in 0..<7 {
            let x = x1 - 22 - span + CGFloat(i) * span / 7 + span / 14
            let turned = i < done
            var c = ctx
            c.translateBy(x: x, y: loop.cy - 1)
            c.scaleBy(x: turned ? -1 : 1, y: 1)
            if turned { c.opacity = 0.55 }
            c.draw(dolphin, at: .zero)
        }
        // The obelisk Augustus brought from Egypt, in the middle.
        let ob = Path { p in
            p.move(to: CGPoint(x: loop.cx - 3, y: loop.cy + 6)); p.addLine(to: CGPoint(x: loop.cx - 2, y: loop.cy - 18))
            p.addLine(to: CGPoint(x: loop.cx, y: loop.cy - 22)); p.addLine(to: CGPoint(x: loop.cx + 2, y: loop.cy - 18))
            p.addLine(to: CGPoint(x: loop.cx + 3, y: loop.cy + 6)); p.closeSubpath()
        }
        ctx.fill(ob, with: .color(Color(hex: 0xc9a46a)))
        ctx.stroke(ob, with: .color(Color(hex: 0x7a5a2a)), lineWidth: 0.8)
        // The metae: three gilded cones at each end.
        for x in [x0 - 3, x1 + 3] {
            for j in -1...1 {
                let cx = x, cy = loop.cy + CGFloat(j) * 5
                let cone = Path { p in
                    p.move(to: CGPoint(x: cx - 3, y: cy + 3)); p.addLine(to: CGPoint(x: cx, y: cy - 9))
                    p.addLine(to: CGPoint(x: cx + 3, y: cy + 3)); p.closeSubpath()
                }
                ctx.fill(cone, with: .color(Color(hex: Lu.gold)))
                ctx.stroke(cone, with: .color(Color(hex: 0x8a6a1a)), lineWidth: 0.7)
            }
        }
    }

    /// A chariot seen from above: two horses ahead, the car in team colours. Ours wears a gold ring.
    private func drawMini(_ ctx: GraphicsContext, at p: CGPoint, heading: Double, team: Int, me: Bool, t: Double) {
        var c = ctx
        c.translateBy(x: p.x, y: p.y)
        c.rotate(by: .radians(heading))
        if me {
            c.fill(Path(ellipseIn: CGRect(x: -15, y: -10, width: 30, height: 20)), with: .color(Color(hex: Lu.gold).opacity(0.45)))
        }
        // Dust behind.
        for j in 0..<3 {
            let f = (t * 2.2 + Double(j) / 3).truncatingRemainder(dividingBy: 1)
            let rr = 2 + 4 * f
            c.fill(Path(ellipseIn: CGRect(x: -10 - 10 * f - rr, y: -rr + CGFloat(j - 1) * 2, width: rr * 2, height: rr * 2)),
                   with: .color(Color(hex: 0xf3e2b8).opacity(0.55 * (1 - f))))
        }
        // Horses.
        for side in [-1.0, 1.0] {
            c.fill(Path(ellipseIn: CGRect(x: 1, y: CGFloat(side) * 2.6 - 1.8, width: 10, height: 3.6)), with: .color(Color(hex: 0x6a4224)))
        }
        // Car.
        let car = CGRect(x: -7, y: -4.5, width: 8, height: 9)
        c.fill(Path(roundedRect: car, cornerRadius: 2.5), with: .color(Color(hex: crTeams[team].hex)))
        c.stroke(Path(roundedRect: car, cornerRadius: 2.5), with: .color(me ? Color(hex: Lu.gold) : .black.opacity(0.6)), lineWidth: me ? 1.6 : 0.8)
    }
}

/// The still Circus, drawn once per lap (Equatable: a 30 Hz tick never touches it).
private struct CRCircusGround: View, Equatable {
    let lap: Int
    let crowd: CRCrowd
    static func == (a: Self, b: Self) -> Bool { a.lap == b.lap && a.crowd === b.crowd }
    var body: some View {
        Canvas { ctx, size in CROverview.drawGround(ctx, size, done: lap, crowd: crowd) }
    }
}

/// The crowd's seats for one frame size: built once, then the ground fills each colour as one
/// path, and the live layer looks only at the seats the arena doesn't cover.
private final class CRCrowd {
    struct Seat { let rect: CGRect; let k: Int; let c: Int }
    let colors: [Color] = [0xd8443a, 0x3f7fd0, 0x3f9a4a, 0xf1ece0, 0x8a5a3a, 0xe2b48a].map { Color(hex: UInt($0)).opacity(0.8) }
    private(set) var size: CGSize = .zero
    private(set) var open: [Seat] = []
    private(set) var restPaths: [(Color, Path)] = []

    func prepare(_ size: CGSize, arena: Path, gates: CGRect) {
        guard size != self.size else { return }
        self.size = size
        var paths = Array(repeating: Path(), count: colors.count)
        var open: [Seat] = []
        var k = 0
        let w = size.width, h = size.height
        // The same seats, in the same order, as the crowd has always been drawn.
        for row in stride(from: CGFloat(4), to: h, by: 7) {
            for col in stride(from: CGFloat(row.truncatingRemainder(dividingBy: 14) == 4 ? 2 : 5.5), to: w, by: 7) {
                k += 1
                let c = (k * 7) % 6
                let rect = CGRect(x: col - 2.2, y: row - 2.2, width: 4.4, height: 4.4)
                paths[c].addEllipse(in: rect)
                // Can a jump be seen here? Not if the arena (with its rim) or the gates cover it.
                let reach = rect.insetBy(dx: -3, dy: -4.5)
                let pts = [CGPoint(x: reach.midX, y: reach.midY), CGPoint(x: reach.minX, y: reach.minY), CGPoint(x: reach.maxX, y: reach.minY),
                           CGPoint(x: reach.minX, y: reach.maxY), CGPoint(x: reach.maxX, y: reach.maxY),
                           CGPoint(x: reach.midX, y: reach.minY), CGPoint(x: reach.midX, y: reach.maxY),
                           CGPoint(x: reach.minX, y: reach.midY), CGPoint(x: reach.maxX, y: reach.midY)]
                if !reach.intersects(gates) && !pts.contains(where: { arena.contains($0) }) {
                    open.append(Seat(rect: rect, k: k, c: c))
                }
            }
        }
        self.open = open
        restPaths = zip(colors, paths).map { ($0, $1) }
    }
}

// MARK: The herald

private struct CRHerald: View {
    @ObservedObject var model: CircusModel

    var body: some View {
        let q = model.q
        let after = model.stage == .result
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(headline).font(luFont(13, .heavy)).tracking(1.2)
                    .foregroundStyle(Color(hex: after ? (model.lastRight ? 0x2e7d32 : 0xb3261e) : 0x8a6a3a))
                if model.stage == .starting {
                    Text(model.off ? "And they're off!" : "Ready… steady…").font(luSerif(30, .black))
                        .foregroundStyle(Color(hex: Lu.inkDark))
                } else if after {
                    Text(q.why).font(luFont(q.why.count > 44 ? 15 : 18, .heavy))
                        .foregroundStyle(Color(hex: Lu.inkDark))
                        .lineLimit(3).minimumScaleFactor(0.7)
                } else {
                    Text(q.cue)
                        .font(q.kind == 0 || (q.kind == 3 && !q.cue.hasPrefix("“")) || q.cue.count <= 14 ? luSerif(q.cue.count > 16 ? 24 : 32, .black)
                              : luFont(q.cue.count > 34 ? 17 : 20, .heavy))
                        .foregroundStyle(Color(hex: Lu.inkDark))
                        .lineLimit(2).minimumScaleFactor(0.7)
                    if let g = q.gloss {
                        Text(g).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x6a4a8a))
                            .lineLimit(1).minimumScaleFactor(0.7)
                    }
                }
            }
            Spacer(minLength: 0)
            if model.stage == .asking || model.stage == .charging {
                LibrarySpeakerButton(size: 40) { LibraryVoice.say(model.q.say) }
            }
        }
        .padding(.horizontal, 12).padding(.vertical, 7)
        .frame(maxWidth: .infinity, minHeight: 84, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: 0xfdf6e3))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: Lu.goldLine), lineWidth: 3)))
        .shadow(color: .black.opacity(0.3), radius: 6, y: 3)
        // A new call replaces the old one outright — never a cross-fade of two questions.
        .transaction { $0.animation = nil }
    }

    private var headline: String {
        switch model.stage {
        case .starting: return "THE MAGISTRATE DROPS THE WHITE CLOTH"
        case .result: return model.lastRight ? "CLEAN TURN! ✓" : "THE RIGHT GATE WAS…"
        default: return "LAP \(model.lap + 1) · " + model.q.ask
        }
    }
}

/// One board per gate — readable at a glance, and tappable.
private struct CRBoards: View {
    @ObservedObject var model: CircusModel

    var body: some View {
        let live = model.stage == .asking || model.stage == .charging || model.stage == .result
        HStack(spacing: 8) {
            ForEach(Array(model.q.options.enumerated()), id: \.offset) { i, o in
                board(i, o)
            }
        }
        .opacity(live ? 1 : 0)
        .allowsHitTesting(model.stage == .asking)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.stage)
        .id(model.roundNo)
    }

    private func board(_ i: Int, _ o: CROpt) -> some View {
        let revealed = model.stage == .result
        let isAnswer = revealed && i == model.q.correct
        let wrongPick = revealed && model.picked == i && i != model.q.correct
        let here = model.picked == i
        let gate = Color(hex: crGateHex[i % crGateHex.count])
        return VStack(spacing: 1) {
            content(o)
        }
        .opacity(revealed && !isAnswer && !wrongPick ? 0.4 : 1)
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(
            Color(hex: 0xfdf6e3)
                .overlay(alignment: .top) { gate.frame(height: 7) }
                .clipShape(RoundedRectangle(cornerRadius: 14))
        )
        .overlay(RoundedRectangle(cornerRadius: 14)
            .stroke(isAnswer ? Color(hex: Lu.gold) : (wrongPick ? Color(hex: 0xb3261e) : gate.opacity(here ? 1 : 0.7)),
                    style: answerStroke(wrongPick ? .wrong : nil, width: isAnswer || wrongPick ? 5 : (here ? 4 : 2.5))))
        .answerMark(right: isAnswer, wrong: wrongPick, size: 26, inset: 6)
        .shadow(color: isAnswer ? Color(hex: Lu.gold) : .black.opacity(0.25), radius: isAnswer ? 10 : 3, y: 2)
        .scaleEffect(isAnswer ? 1.06 : (wrongPick ? 0.94 : 1))
        .contentShape(Rectangle())
        .onTapGesture { model.choose(i) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(o.text + (isAnswer ? ", right answer" : (wrongPick ? ", wrong" : "")))
        .accessibilityAddTraits(.isButton)
    }

    @ViewBuilder private func content(_ o: CROpt) -> some View {
            if let e = o.emoji {
                Text(e).font(.system(size: 34))
                if model.d >= 2 { Text(o.text).font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.inkDark)) }
            } else {
                Text(o.text).font(luFont(o.text.count > 16 ? 14 : 17, .heavy))
                    .foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(2).minimumScaleFactor(0.7).multilineTextAlignment(.center)
            }
    }
}

// MARK: The driver's view

/// Down the track from the driver's car: the spina on the left with its obelisk and the metae at
/// the far end, the gates rolling up, rivals ahead kicking up dust, our own horses at the bottom.
/// Drag to steer; lift (or tap) to charge through that gate.
private struct CRTrack: View {
    @ObservedObject var model: CircusModel
    let size: CGSize
    @State private var skid: CGFloat = 0

    private let farScale: CGFloat = 0.3

    var body: some View {
        let w = size.width, h = size.height
        let near = h - 92
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
            let now = tl.date
            let t = now.timeIntervalSinceReferenceDate
            let moving = model.stage == .asking || model.stage == .charging || model.stage == .result
                || (model.stage == .starting && now >= model.goAt)
            let fast = model.stage == .charging || (model.stage == .result && model.lastRight)
            let gD = model.gateD(now)
            let showGates = model.stage == .asking || model.stage == .charging
            // Far to near: rivals beyond the gates, the gates, rivals nearer than them.
            let rivals = model.order.filter { $0 != model.team }
                .map { ($0, model.depth[$0]?.at(now) ?? -1) }
                .sorted { $0.1 > $1.1 }
            ZStack {
                // The sand, barrier, ruts and spina never move: drawn once, outside the clock.
                CRTrackStill(size: size, top: false).equatable()
                Canvas { ctx, _ in
                    let roll = moving ? t * (fast ? 1.5 : 0.8) : 0
                    drawStones(ctx, w: w, h: h, roll: roll)
                }
                CRTrackStill(size: size, top: true).equatable()
                Canvas { ctx, _ in
                    for (tm, D) in rivals where D > gD { drawRival(ctx, team: tm, D: D, w: w, near: near, t: t) }
                    if showGates { drawGates(ctx, w: w, near: near, D: gD) }
                    for (tm, D) in rivals where D <= gD && D > -0.45 { drawRival(ctx, team: tm, D: D, w: w, near: near, t: t) }
                    if moving { drawDust(ctx, x: laneX(model.lane, depth: 0, w: w), y: h - 20, t: t, big: fast) }
                    if fast { drawSpeedLines(ctx, w: w, h: h, t: t) }
                }
                CRChariot(team: model.team, t: t, happy: model.stage == .result && model.lastRight,
                          lean: model.stage == .result && !model.lastRight ? 9 : (model.lane - model.lane.rounded()) * 14)
                    .position(x: laneX(model.lane, depth: 0, w: w), y: h - 64)
                    .modifier(ForumShake(amount: 10, shakes: skid))
                // Dust thrown up as we overtake (or as a rival thunders past us).
                if model.overtakes > 0 {
                    FeelDust(color: Color(hex: 0xd9bd8a), count: 10, spread: 90, rise: 40, blob: 34, seed: model.overtakes)
                        .id("o\(model.overtakes)")
                        .position(x: laneX(model.lane, depth: 0, w: w), y: h - 24)
                }
                if model.passedBy > 0 {
                    FeelDust(color: Color(hex: 0xcfb07a), count: 8, spread: 70, rise: 30, blob: 30, seed: model.passedBy + 50)
                        .id("p\(model.passedBy)")
                        .position(x: laneX(model.lane, depth: 0, w: w) + 60, y: h - 30)
                }
                if model.stage == .result && !model.news.isEmpty {
                    CRNews(text: model.news, good: model.lastRight)
                        .position(x: w / 2, y: h * 0.36)
                        .allowsHitTesting(false)
                }
                if model.stage == .result && model.lastRight {
                    CRCheer().position(x: w / 2, y: h * 0.5).allowsHitTesting(false)
                }
                if model.stage == .starting {
                    CRMappa(goAt: model.goAt).position(x: w / 2, y: h * 0.3).allowsHitTesting(false)
                }
            }
        }
        // The camera lurches forward on an overtake.
        .shellFrame { model.trackFrame = $0 }
        .modifier(FeelBump(t: CGFloat(model.overtakes), dy: -6, grow: 0.045))
        .contentShape(Rectangle())
        .gesture(DragGesture(minimumDistance: 0)
            .onChanged { v in
                withAnimation(.interactiveSpring()) { model.steer(to: laneIndex(atX: v.location.x, w: w)) }
            }
            .onEnded { v in
                // Commit only a real steer (the finger travelled) or a tap on a gate — a stray
                // touch on the sand mustn't send the chariot through a gate.
                let D = model.gateD(Date())
                let gy = y(D, near: h - 92), s = scale(D)
                let onGate = v.startLocation.y > gy - 160 * s && v.startLocation.y < gy + 16
                if abs(v.translation.width) > 30 || onGate {
                    model.choose(Int(laneIndex(atX: v.location.x, w: w).rounded()))
                }
            })
        .onChange(of: model.stage) { s in
            if s == .result && !model.lastRight { withAnimation(.linear(duration: 0.5)) { skid += 1 } }
        }
    }

    private func laneWidth(_ w: CGFloat) -> CGFloat { w * 0.8 / CGFloat(max(2, model.lanes)) }
    private func laneX(_ l: Double, depth: Double, w: CGFloat) -> CGFloat {
        let s = farScale + (1 - farScale) * CGFloat(1 - depth)
        let off = (CGFloat(l) - CGFloat(model.lanes - 1) / 2) * laneWidth(w)
        return w / 2 + 14 + off * s
    }
    private func laneIndex(atX x: CGFloat, w: CGFloat) -> Double {
        let off = (x - w / 2 - 14) / laneWidth(w) + CGFloat(model.lanes - 1) / 2
        return Double(max(0, min(CGFloat(model.lanes - 1), off)))
    }
    private func scale(_ D: Double) -> CGFloat { Self.sScale(D) }
    private func y(_ depth: Double, near: CGFloat) -> CGFloat { Self.sY(depth, near: near) }
    private func edges(_ yy: CGFloat, w: CGFloat, h: CGFloat) -> (CGFloat, CGFloat) { Self.sEdges(yy, w: w, h: h) }
    private static let farK: CGFloat = 0.3
    fileprivate static func sScale(_ D: Double) -> CGFloat { farK + (1 - farK) * CGFloat(1 - D) }
    /// Screen y for a depth (1 far … 0 near; negative = beside / behind us).
    fileprivate static func sY(_ depth: Double, near: CGFloat) -> CGFloat {
        let p = pow(max(0, 1 - depth), 1.6)
        return 8 + (near - 8) * CGFloat(p)
    }
    fileprivate static func sEdges(_ yy: CGFloat, w: CGFloat, h: CGFloat) -> (CGFloat, CGFloat) {
        let f = yy / h
        let farHalf = w * 0.46 * farK, nearHalf = w * 0.56
        let half = farHalf + (nearHalf - farHalf) * f
        return (w / 2 + 14 - half, w / 2 + 14 + half)
    }

    /// The still ground under the stones: the sand and the white outer barrier.
    fileprivate static func drawSand(_ ctx: GraphicsContext, w: CGFloat, h: CGFloat) {
        let (l0, r0) = sEdges(0, w: w, h: h), (l1, r1) = sEdges(h, w: w, h: h)
        var sand = Path()
        sand.move(to: CGPoint(x: l0, y: 0)); sand.addLine(to: CGPoint(x: r0, y: 0))
        sand.addLine(to: CGPoint(x: r1, y: h)); sand.addLine(to: CGPoint(x: l1, y: h)); sand.closeSubpath()
        ctx.fill(sand, with: .linearGradient(Gradient(colors: [Color(hex: 0xdcbd84), Color(hex: 0xebcd90), Color(hex: 0xd2aa69)]),
                                             startPoint: .zero, endPoint: CGPoint(x: 0, y: h)))
        // The outer barrier (right) — white podium wall.
        var rail = Path()
        rail.move(to: CGPoint(x: r0, y: 0)); rail.addLine(to: CGPoint(x: r1, y: h))
        ctx.stroke(rail, with: .color(Color(hex: 0xf4ecda)), lineWidth: 6)
    }

    /// Ruts and stones streaming past (the moving part of the ground).
    private func drawStones(_ ctx: GraphicsContext, w: CGFloat, h: CGFloat, roll: Double) {
        let stone = Color(hex: 0xa98552).opacity(0.55)
        for j in 0..<18 {
            let f = (Double(j) / 18 + roll + Double(j % 3) * 0.13).truncatingRemainder(dividingBy: 1)
            let d = 1 - f
            let lx = (Double((j * 37) % 100) / 100) * 2.6 - 1.3
            let s = scale(d)
            let p = CGPoint(x: w / 2 + 14 + CGFloat(lx) * w * 0.4 * s, y: y(d, near: h))
            let r = 1.5 + 3.5 * CGFloat(1 - d)
            ctx.fill(Path(ellipseIn: CGRect(x: p.x - r * 1.6, y: p.y - r / 2, width: r * 3.2, height: r)), with: .color(stone))
        }
    }

    /// The still ground over the stones: the long faint wheel ruts.
    fileprivate static func drawRuts(_ ctx: GraphicsContext, w: CGFloat, h: CGFloat) {
        for k in [-0.55, -0.18, 0.18, 0.55] {
            var rut = Path()
            rut.move(to: CGPoint(x: w / 2 + 14 + CGFloat(k) * w * 0.4 * farK, y: 8))
            rut.addLine(to: CGPoint(x: w / 2 + 14 + CGFloat(k) * w * 0.4, y: h))
            ctx.stroke(rut, with: .color(Color(hex: 0xb38a50).opacity(0.25)), lineWidth: 2)
        }
    }

    /// The spina runs along our left: a marble wall with statues, Augustus's obelisk, and the
    /// three gilded cones of the meta where the track turns at the far end.
    fileprivate static func drawSpina(_ ctx: GraphicsContext, w: CGFloat, h: CGFloat, near: CGFloat) {
        let (l0, _) = sEdges(0, w: w, h: h), (l1, _) = sEdges(h, w: w, h: h)
        let topH0: CGFloat = 5, topH1: CGFloat = 60
        // Side face of the wall.
        var face = Path()
        face.move(to: CGPoint(x: l0, y: 2)); face.addLine(to: CGPoint(x: l1, y: h))
        face.addLine(to: CGPoint(x: l1 - 34, y: h - topH1)); face.addLine(to: CGPoint(x: l0 - 3, y: 2 - topH0)); face.closeSubpath()
        ctx.fill(face, with: .linearGradient(Gradient(colors: [Color(hex: 0xd9cdb4), Color(hex: 0xbfae8c)]),
                                             startPoint: CGPoint(x: l1, y: h), endPoint: CGPoint(x: l1 - 40, y: h - 60)))
        ctx.stroke(face, with: .color(Color(hex: 0x8e7b58)), lineWidth: 1.2)
        // Panels on the wall.
        for k in 1..<8 {
            let d = Double(k) / 8
            let yy = sY(1 - d, near: h)
            let (lx, _) = sEdges(yy, w: w, h: h)
            let hh = topH0 + (topH1 - topH0) * yy / h
            var seam = Path()
            seam.move(to: CGPoint(x: lx, y: yy)); seam.addLine(to: CGPoint(x: lx - hh * 0.55, y: yy - hh))
            ctx.stroke(seam, with: .color(Color(hex: 0x8e7b58).opacity(0.6)), lineWidth: 1)
        }
        // A statue and the obelisk standing on the spina.
        for (D, tall, isObelisk) in [(0.78, 110.0, true), (0.5, 46.0, false), (0.28, 52.0, false)] {
            let yy = sY(D, near: h)
            let (lx, _) = sEdges(yy, w: w, h: h)
            let s = sScale(D)
            let hh = topH0 + (topH1 - topH0) * yy / h
            let base = CGPoint(x: lx - hh * 0.3, y: yy - hh * 0.55)
            if isObelisk {
                let bw = 12 * s, th = CGFloat(tall) * s
                var ob = Path()
                ob.move(to: CGPoint(x: base.x - bw / 2, y: base.y)); ob.addLine(to: CGPoint(x: base.x - bw * 0.35, y: base.y - th))
                ob.addLine(to: CGPoint(x: base.x, y: base.y - th - 9 * s)); ob.addLine(to: CGPoint(x: base.x + bw * 0.35, y: base.y - th))
                ob.addLine(to: CGPoint(x: base.x + bw / 2, y: base.y)); ob.closeSubpath()
                ctx.fill(ob, with: .linearGradient(Gradient(colors: [Color(hex: 0xd9b27a), Color(hex: 0xa8804a)]),
                                                   startPoint: CGPoint(x: base.x - bw, y: 0), endPoint: CGPoint(x: base.x + bw, y: 0)))
                for g in 0..<5 {   // hieroglyphs
                    let gy = base.y - th * (0.2 + 0.15 * CGFloat(g))
                    ctx.fill(Path(CGRect(x: base.x - 1.5 * s, y: gy, width: 3 * s, height: 2 * s)), with: .color(Color(hex: 0x6a4a2a).opacity(0.6)))
                }
            } else {
                let s2 = s * CGFloat(tall) / 50
                ctx.fill(Path(CGRect(x: base.x - 7 * s2, y: base.y - 10 * s2, width: 14 * s2, height: 10 * s2)), with: .color(Color(hex: 0xe8e0cc)))
                ctx.fill(Path(roundedRect: CGRect(x: base.x - 4.5 * s2, y: base.y - 34 * s2, width: 9 * s2, height: 24 * s2), cornerRadius: 3 * s2),
                         with: .color(Color(hex: 0xf3eadb)))
                ctx.fill(Path(ellipseIn: CGRect(x: base.x - 4 * s2, y: base.y - 42 * s2, width: 8 * s2, height: 8 * s2)), with: .color(Color(hex: 0xf3eadb)))
                ctx.fill(Path(roundedRect: CGRect(x: base.x + 3 * s2, y: base.y - 40 * s2, width: 3 * s2, height: 14 * s2), cornerRadius: 1.5 * s2),
                         with: .color(Color(hex: 0xf3eadb)))
            }
        }
        // The meta at the far end: three gilded cones on a drum.
        let m = CGPoint(x: l0 - 6, y: 6)
        ctx.fill(Path(roundedRect: CGRect(x: m.x - 13, y: m.y - 3, width: 26, height: 6), cornerRadius: 2), with: .color(Color(hex: 0xe8e0cc)))
        for j in -1...1 {
            let cx = m.x + CGFloat(j) * 8
            let cone = Path { p in
                p.move(to: CGPoint(x: cx - 4, y: m.y - 2)); p.addLine(to: CGPoint(x: cx, y: m.y - 24))
                p.addLine(to: CGPoint(x: cx + 4, y: m.y - 2)); p.closeSubpath()
            }
            ctx.fill(cone, with: .linearGradient(Gradient(colors: [Color(hex: 0xffe08a), Color(hex: 0xc9961f)]),
                                                 startPoint: CGPoint(x: cx - 4, y: 0), endPoint: CGPoint(x: cx + 4, y: 0)))
        }
    }

    private func drawGates(_ ctx: GraphicsContext, w: CGFloat, near: CGFloat, D: Double) {
        let s = scale(D)
        let gy = y(D, near: near)
        let lw = laneWidth(w) * s
        for i in 0..<model.lanes {
            let cx = laneX(Double(i), depth: D, w: w)
            let col = Color(hex: crGateHex[i % crGateHex.count])
            let gw = lw * 0.88, gh = 128 * s, postW = 9 * s
            for side in [-1.0, 1.0] {
                let r = CGRect(x: cx + CGFloat(side) * gw / 2 - postW / 2, y: gy - gh, width: postW, height: gh)
                ctx.fill(Path(roundedRect: r, cornerRadius: 2 * s), with: .color(Color(hex: 0xf1e7cf)))
                ctx.stroke(Path(roundedRect: r, cornerRadius: 2 * s), with: .color(.black.opacity(0.25)), lineWidth: 1)
            }
            let lintel = CGRect(x: cx - gw / 2 - postW, y: gy - gh - 20 * s, width: gw + postW * 2, height: 24 * s)
            ctx.fill(Path(roundedRect: lintel, cornerRadius: 5 * s), with: .color(col))
            ctx.stroke(Path(roundedRect: lintel, cornerRadius: 5 * s), with: .color(.black.opacity(0.3)), lineWidth: 1.5)
            // Pennant: the gate's picture or word.
            let o = model.q.options.indices.contains(i) ? model.q.options[i] : CROpt(emoji: nil, text: "")
            let banner = CGRect(x: cx - gw * 0.36, y: gy - gh + 4 * s, width: gw * 0.72, height: 58 * s)
            var pen = Path()
            pen.move(to: CGPoint(x: banner.minX, y: banner.minY)); pen.addLine(to: CGPoint(x: banner.maxX, y: banner.minY))
            pen.addLine(to: CGPoint(x: banner.maxX, y: banner.maxY)); pen.addLine(to: CGPoint(x: banner.midX, y: banner.maxY - 12 * s))
            pen.addLine(to: CGPoint(x: banner.minX, y: banner.maxY)); pen.closeSubpath()
            ctx.fill(pen, with: .color(Color(hex: 0xfdf6e3)))
            ctx.stroke(pen, with: .color(col), lineWidth: 2.5 * s)
            if let e = o.emoji {
                ctx.draw(Text(e).font(.system(size: 32 * s)), at: CGPoint(x: banner.midX, y: banner.midY - 5 * s))
            } else {
                let full = ctx.resolve(Text(o.text).font(luFont(14 * s, .heavy)))
                let wide = full.measure(in: CGSize(width: 2000, height: 200)).width
                let fit = wide > banner.width * 0.9 ? 14 * s * banner.width * 0.9 / wide : 14 * s
                ctx.draw(Text(o.text).font(luFont(fit, .heavy)).foregroundColor(Color(hex: Lu.inkDark)),
                         at: CGPoint(x: banner.midX, y: banner.midY - 5 * s))
            }
        }
    }

    /// A rival chariot from behind, galloping, with its dust.
    private func drawRival(_ ctx: GraphicsContext, team tm: Int, D: Double, w: CGFloat, near: CGFloat, t: Double) {
        let s = scale(max(0, D)) * 0.95
        let ourRight = model.lane > Double(model.lanes - 1) / 2 + 0.01
        let side: CGFloat = D < 0.25 ? (ourRight ? -1.0 : 1.0) : [-1, 1, -1, 1][tm] * (tm >= 2 ? 0.55 : 0.85)
        let x = w / 2 + 14 + side * w * 0.36 * scale(max(0, D))
        let yy = y(D, near: near) + 30 * s
        let col = Color(hex: crTeams[tm].hex)
        let g = sin(t * 13 + Double(tm))
        // Dust.
        for j in 0..<5 {
            let f = (t * 1.4 + Double(j) / 5).truncatingRemainder(dividingBy: 1)
            let r = (8 + 22 * f) * s
            let p = CGPoint(x: x + CGFloat(sin(Double(j) * 2.1)) * 14 * s, y: yy - 6 * s + CGFloat(f) * 12 * s)
            ctx.fill(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r * 0.6, width: r * 2, height: r * 1.2)),
                     with: .color(Color(hex: 0xf1dfb4).opacity(0.5 * (1 - f))))
        }
        // Horses' legs and bodies (from behind).
        for hs in [-1.0, 1.0] {
            let hx = x + CGFloat(hs) * 14 * s
            for ls in [-1.0, 1.0] {
                let lift = CGFloat(g * hs * ls) * 4 * s
                ctx.fill(Path(roundedRect: CGRect(x: hx + CGFloat(ls) * 5 * s - 3 * s, y: yy - 46 * s - lift, width: 6 * s, height: 22 * s),
                              cornerRadius: 3 * s), with: .color(Color(hex: 0x4e2f18)))
            }
            ctx.fill(Path(ellipseIn: CGRect(x: hx - 9 * s, y: yy - 82 * s - CGFloat(g * hs) * 1.5 * s, width: 18 * s, height: 13 * s)),
                     with: .color(Color(hex: 0x5e3a1e)))   // head beyond
            ctx.fill(Path(ellipseIn: CGRect(x: hx - 15 * s, y: yy - 74 * s, width: 30 * s, height: 34 * s)),
                     with: .color(Color(hex: 0x7a4e2c)))   // rump
            ctx.fill(Path(roundedRect: CGRect(x: hx - 2.5 * s, y: yy - 56 * s, width: 5 * s, height: 18 * s), cornerRadius: 2.5 * s),
                     with: .color(Color(hex: 0x2e1c0e)))   // tail
        }
        // Wheels and car.
        for ws in [-1.0, 1.0] {
            ctx.fill(Path(roundedRect: CGRect(x: x + CGFloat(ws) * 24 * s - 3.5 * s, y: yy - 30 * s, width: 7 * s, height: 30 * s), cornerRadius: 3 * s),
                     with: .color(Color(hex: 0x3e2614)))
        }
        let car = CGRect(x: x - 21 * s, y: yy - 30 * s, width: 42 * s, height: 22 * s)
        ctx.fill(Path(roundedRect: car, cornerRadius: 6 * s), with: .color(col))
        ctx.stroke(Path(roundedRect: car, cornerRadius: 6 * s), with: .color(.black.opacity(0.35)), lineWidth: 1)
        ctx.fill(Path(roundedRect: CGRect(x: x - 22 * s, y: yy - 32 * s, width: 44 * s, height: 4 * s), cornerRadius: 2 * s),
                 with: .color(Color(hex: Lu.gold)))
        // Driver in team colours.
        ctx.fill(Path(roundedRect: CGRect(x: x - 9 * s, y: yy - 50 * s, width: 18 * s, height: 20 * s), cornerRadius: 5 * s), with: .color(col))
        ctx.stroke(Path(roundedRect: CGRect(x: x - 9 * s, y: yy - 50 * s, width: 18 * s, height: 20 * s), cornerRadius: 5 * s),
                   with: .color(.black.opacity(0.3)), lineWidth: 0.8)
        ctx.fill(Path(ellipseIn: CGRect(x: x - 6 * s, y: yy - 61 * s, width: 12 * s, height: 12 * s)), with: .color(Color(hex: 0x9aa0a8)))
    }

    private func drawDust(_ ctx: GraphicsContext, x: CGFloat, y: CGFloat, t: Double, big: Bool) {
        for j in 0..<8 {
            let f = (t * (big ? 2.2 : 1.4) + Double(j) / 8).truncatingRemainder(dividingBy: 1)
            let r = CGFloat(10 + (big ? 34 : 22) * f)
            let px = x + CGFloat(sin(Double(j) * 1.7)) * 40 + CGFloat(j % 2 == 0 ? -1 : 1) * CGFloat(f) * 40
            let py = y + CGFloat(f) * 30
            ctx.fill(Path(ellipseIn: CGRect(x: px - r, y: py - r * 0.6, width: r * 2, height: r * 1.2)),
                     with: .color(Color(hex: 0xf1dfb4).opacity(0.55 * (1 - f))))
        }
    }

    private func drawSpeedLines(_ ctx: GraphicsContext, w: CGFloat, h: CGFloat, t: Double) {
        for j in 0..<10 {
            let f = (t * 2.5 + Double(j) / 10).truncatingRemainder(dividingBy: 1)
            let left = j % 2 == 0
            let x0 = left ? w * 0.08 : w * 0.92
            let yy = h * 0.1 + CGFloat((j * 53) % 80) / 100 * h
            var p = Path()
            p.move(to: CGPoint(x: x0, y: yy + CGFloat(f) * 60))
            p.addLine(to: CGPoint(x: x0 + (left ? -8 : 8), y: yy + CGFloat(f) * 60 + 50))
            ctx.stroke(p, with: .color(.white.opacity(0.6 * (1 - f))), style: StrokeStyle(lineWidth: 3, lineCap: .round))
        }
    }
}

/// The driver's view's still ground: the sand and barrier (under the stones), or the long ruts
/// and the spina (over them). Equatable on its size, so the track's 30 Hz tick never redraws it.
private struct CRTrackStill: View, Equatable {
    let size: CGSize
    let top: Bool
    var body: some View {
        Canvas { ctx, _ in
            let w = size.width, h = size.height
            if top {
                CRTrack.drawRuts(ctx, w: w, h: h)
                CRTrack.drawSpina(ctx, w: w, h: h, near: h - 92)
            } else {
                CRTrack.drawSand(ctx, w: w, h: h)
            }
        }
    }
}

/// Our own chariot from behind: two horses, the car and the driver in our team's colours.
private struct CRChariot: View {
    let team: Int
    let t: Double
    let happy: Bool
    let lean: Double

    var body: some View {
        let gallop = sin(t * 14)
        let col = Color(hex: crTeams[team].hex)
        let dark = Color(hex: team == 1 ? 0xb9b2a0 : 0x000000).opacity(team == 1 ? 1 : 0.35)
        return ZStack {
            Path { p in
                p.move(to: CGPoint(x: 70, y: 100)); p.addLine(to: CGPoint(x: 44, y: 50))
                p.move(to: CGPoint(x: 80, y: 100)); p.addLine(to: CGPoint(x: 106, y: 50))
            }
            .stroke(Color(hex: 0x5a3a1a), lineWidth: 2)
            CRHorse(phase: gallop).offset(x: -30, y: -38 + CGFloat(gallop) * 2)
            CRHorse(phase: -gallop).offset(x: 30, y: -38 - CGFloat(gallop) * 2)
            ForEach([-1.0, 1.0], id: \.self) { side in
                RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x4a2f1e))
                    .frame(width: 10, height: 44).offset(x: CGFloat(side) * 40, y: 46)
            }
            RoundedRectangle(cornerRadius: 10)
                .fill(col)
                .overlay(RoundedRectangle(cornerRadius: 10).fill(LinearGradient(colors: [.clear, .black.opacity(0.25)], startPoint: .top, endPoint: .bottom)))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(dark, lineWidth: 1.5))
                .frame(width: 72, height: 36).offset(y: 50)
            Capsule().fill(Color(hex: Lu.gold)).frame(width: 76, height: 6).offset(y: 33)
            ZStack {
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(Color(hex: 0xe2b48a)).frame(width: 7, height: 24)
                        .rotationEffect(.degrees(happy ? side * 150 : side * 30), anchor: .top)
                        .offset(x: CGFloat(side) * 14, y: 6)
                }
                RoundedRectangle(cornerRadius: 10).fill(col).frame(width: 34, height: 34).offset(y: 10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(dark, lineWidth: 1).frame(width: 34, height: 34).offset(y: 10))
                Circle().fill(Color(hex: 0x5a3a22)).frame(width: 22).offset(y: -12)
                ForumDome().fill(Color(hex: 0xb9bec6)).frame(width: 26, height: 12).offset(y: -18)
            }
            .offset(y: happy ? 4 : 10)
        }
        .frame(width: 150, height: 150)
        .rotationEffect(.degrees(lean))
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: happy)
    }
}

/// A horse seen from behind: rump, tail, legs pumping, head and ears beyond.
private struct CRHorse: View {
    let phase: Double
    var body: some View {
        ZStack {
            Ellipse().fill(Color(hex: 0x6a4224)).frame(width: 20, height: 26).offset(y: -30)
            ForEach([-1.0, 1.0], id: \.self) { s in
                ForumTriangle().fill(Color(hex: 0x5a361c)).frame(width: 7, height: 9).offset(x: CGFloat(s) * 6, y: -45)
            }
            Capsule().fill(Color(hex: 0x3a2412)).frame(width: 10, height: 26).offset(y: -18)
            ForEach([-1.0, 1.0], id: \.self) { s in
                Capsule().fill(Color(hex: 0x5a361c)).frame(width: 9, height: 26)
                    .offset(x: CGFloat(s) * 9, y: 22 + CGFloat(phase * s) * 5)
            }
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0x8a5a34), Color(hex: 0x5e3a1e)], startPoint: .top, endPoint: .bottom))
                .frame(width: 38, height: 40)
            Capsule().fill(Color(hex: 0x2e1c0e)).frame(width: 8, height: 26)
                .rotationEffect(.degrees(phase * 18), anchor: .top).offset(y: 14)
        }
    }
}

/// "You pass the Greens!" — a banner over the track.
private struct CRNews: View {
    let text: String
    let good: Bool
    @State private var go = false
    var body: some View {
        Text(text)
            .font(luSerif(24, .black))
            .foregroundStyle(.white)
            .padding(.horizontal, 16).padding(.vertical, 8)
            .background(Capsule().fill(Color(hex: good ? 0x2e7d32 : 0xa8322a)))
            .overlay(Capsule().stroke(Color(hex: Lu.gold), lineWidth: 2))
            .shadow(color: .black.opacity(0.4), radius: 6, y: 3)
            .scaleEffect(go ? 1 : 0.5)
            .opacity(go ? 1 : 0)
            .onAppear { withAnimation(.spring(response: 0.35, dampingFraction: 0.55)) { go = true } }
    }
}

/// The crowd throws petals when we turn clean.
private struct CRCheer: View {
    @State private var go = false
    var body: some View {
        ZStack {
            ForEach(0..<10, id: \.self) { i in
                let a = Double(i) / 10 * 2 * .pi
                Text(["🌹", "🌸", "✨"][i % 3]).font(.system(size: 22))
                    .offset(x: go ? CGFloat(cos(a)) * 130 : 0, y: go ? CGFloat(sin(a)) * 80 + 50 : 0)
                    .opacity(go ? 0 : 1)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 1.1)) { go = true } }
    }
}

/// The white cloth (mappa) fluttering down from the magistrate's box — the Romans' starting signal.
private struct CRMappa: View {
    let goAt: Date
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30)) { tl in
            let f = max(0, min(1, 1 - goAt.timeIntervalSince(tl.date) / 1.4))
            let after = tl.date >= goAt
            ZStack {
                if after {
                    Text("GO!").font(luSerif(64, .black))
                        .foregroundStyle(LinearGradient(colors: [.white, Color(hex: Lu.gold)], startPoint: .top, endPoint: .bottom))
                        .shadow(color: .black.opacity(0.5), radius: 5, y: 2)
                } else {
                    RoundedRectangle(cornerRadius: 3).fill(.white)
                        .frame(width: 44, height: 30)
                        .rotationEffect(.degrees(sin(tl.date.timeIntervalSinceReferenceDate * 9) * 14))
                        .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
                        .offset(y: -60 + CGFloat(f) * 120)
                }
            }
        }
    }
}

// MARK: Team pick + podium

private struct CRTeamPick: View {
    @ObservedObject var model: CircusModel

    var body: some View {
        VStack(spacing: 12) {
            Text("PICK YOUR TEAM").font(luSerif(28, .black)).foregroundStyle(Color(hex: Lu.ink))
            Text("Rome had four racing teams. Which will you drive for?")
                .font(luFont(14, .semibold)).foregroundStyle(Color(hex: Lu.inkDim))
                .multilineTextAlignment(.center)
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                ForEach(0..<4, id: \.self) { i in
                    let t = crTeams[i]
                    Button { model.pick(team: i) } label: {
                        VStack(spacing: 4) {
                            CRMiniChariot(hex: t.hex).frame(width: 70, height: 44)
                            Text(t.name).font(luSerif(22, .black))
                            Text(t.latin).font(luFont(12, .heavy)).tracking(1.5).opacity(0.8)
                        }
                        .foregroundStyle(Color(hex: t.ink))
                        .frame(maxWidth: .infinity).padding(.vertical, 12)
                        .background(RoundedRectangle(cornerRadius: 16)
                            .fill(Color(hex: t.hex), pattern: t.pattern, ink: .white.opacity(0.22), unit: 14))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: Lu.gold), lineWidth: 2.5))
                        .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(18)
        .frame(maxWidth: 400)
        .background(crCardBacking)
        .padding(.horizontal, 20)
    }
}

/// The team picker's and the podium's card: the house glass over a near-opaque dusk-brown fill, so
/// the bright stands and the prompt behind don't show through the words.
private var crCardBacking: some View {
    ZStack {
        RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color(hex: 0x24160c).opacity(0.94))
        luGlass(22)
    }
}

/// A little side-on chariot for the team cards and the podium.
private struct CRMiniChariot: View {
    let hex: UInt
    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width, h = sz.height
            // Horse.
            ctx.fill(Path(ellipseIn: CGRect(x: w * 0.42, y: h * 0.22, width: w * 0.42, height: h * 0.34)), with: .color(Color(hex: 0x7a4e2c)))
            ctx.fill(Path(ellipseIn: CGRect(x: w * 0.78, y: h * 0.02, width: w * 0.2, height: h * 0.3)), with: .color(Color(hex: 0x6a4224)))
            for (i, x) in [0.48, 0.58, 0.7, 0.78].enumerated() {
                ctx.fill(Path(CGRect(x: w * x, y: h * 0.5, width: w * 0.04, height: h * (i.isMultiple(of: 2) ? 0.38 : 0.32))), with: .color(Color(hex: 0x4e2f18)))
            }
            // Car + wheel.
            ctx.fill(Path(roundedRect: CGRect(x: w * 0.06, y: h * 0.3, width: w * 0.34, height: h * 0.36), cornerRadius: 5), with: .color(Color(hex: hex)))
            ctx.stroke(Path(roundedRect: CGRect(x: w * 0.06, y: h * 0.3, width: w * 0.34, height: h * 0.36), cornerRadius: 5), with: .color(.black.opacity(0.4)), lineWidth: 1)
            ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.1, y: h * 0.52, width: h * 0.44, height: h * 0.44)), with: .color(Color(hex: 0x3e2614)), lineWidth: 3)
            // Pole to the horse.
            var pole = Path(); pole.move(to: CGPoint(x: w * 0.38, y: h * 0.55)); pole.addLine(to: CGPoint(x: w * 0.55, y: h * 0.45))
            ctx.stroke(pole, with: .color(Color(hex: 0x3e2614)), lineWidth: 2)
        }
    }
}

private struct CRPodium: View {
    @ObservedObject var model: CircusModel
    @State private var pop = false

    var body: some View {
        let place = model.myRank
        let me = crTeams[model.team]
        VStack(spacing: 10) {
            Text(place == 0 ? "VICTORY!" : "RACE OVER").font(luSerif(30, .black))
                .foregroundStyle(LinearGradient(colors: [.white, Color(hex: Lu.gold)], startPoint: .top, endPoint: .bottom))
            Text("The \(me.name) came \(crPlaces[place])" + (place == 0 ? " — the palm branch is yours!" : "."))
                .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.ink)).multilineTextAlignment(.center)
            HStack(alignment: .bottom, spacing: 6) {
                step(1, height: 70)
                step(0, height: 100)
                step(2, height: 50)
            }
            .frame(height: 190)
            Text("4th: \(crTeams[model.order[3]].name)").font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.inkDim))
            if model.bonus > 0 {
                Text("+\(model.bonus) score for the finish").font(luFont(14, .heavy)).foregroundStyle(Color(hex: Lu.gold))
            }
            Text("Winning drivers got a palm branch, a crown — and prize money.")
                .font(luFont(13, .semibold)).foregroundStyle(Color(hex: Lu.inkDim)).multilineTextAlignment(.center)
            Button { model.nextRace() } label: {
                Text("NEXT RACE ▶").font(luFont(18, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    .padding(.horizontal, 28).padding(.vertical, 12)
                    .background(Capsule().fill(Color(hex: Lu.gold)))
            }
            .buttonStyle(.plain)
        }
        .padding(18)
        .frame(maxWidth: 400)
        .background(crCardBacking)
        .padding(.horizontal, 20)
        .scaleEffect(pop ? 1 : 0.9)
        .onAppear { withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { pop = true } }
    }

    private func step(_ rank: Int, height: CGFloat) -> some View {
        let tm = model.order[rank]
        let t = crTeams[tm]
        let mine = tm == model.team
        return VStack(spacing: 4) {
            if rank == 0 { Text("🌿").font(.system(size: 24)) }
            CRMiniChariot(hex: t.hex).frame(width: 62, height: 40)
            Text(mine ? "YOU" : t.name).font(luFont(13, .black)).foregroundStyle(Color(hex: mine ? Lu.gold : Lu.ink))
            ZStack {
                RoundedRectangle(cornerRadius: 6).fill(Color(hex: 0xefe6d2))
                    .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: mine ? Lu.gold : 0x9c8a6a), lineWidth: mine ? 3 : 1.5))
                Text(["I", "II", "III"][rank]).font(luSerif(26, .black)).foregroundStyle(Color(hex: 0x6a5a3a))
            }
            .frame(width: 84, height: height)
        }
    }
}

// MARK: Backdrop

/// The Circus Maximus: sky over the Palatine, packed stands with waving crowds, team bunting.
private struct CRStands: View {
    var paused = false

    /// Walks the crowd: `row(y, r)` per tier, then `fan(x, y, r, k)` per spectator.
    static func crowd(_ ctx: GraphicsContext, _ sz: CGSize, fan: (CGFloat, CGFloat, Int, Int) -> Void, row: (CGFloat, Int) -> Void) {
        let top = sz.height * 0.1, n = 26
        for r in 0..<22 {
            let y = top + CGFloat(r) * sz.height * 0.04
            row(y, r)
            for k in 0..<n { fan((CGFloat(k) + (r.isMultiple(of: 2) ? 0.5 : 0)) * sz.width / CGFloat(n), y, r, k) }
        }
    }

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(hex: 0x5aa0d8), Color(hex: 0xa8d4ee), Color(hex: 0xf3dcae)], startPoint: .top, endPoint: .bottom)
                Ellipse().fill(Color(hex: 0x7a9a5a)).frame(width: w * 1.3, height: h * 0.2).position(x: w * 0.3, y: h * 0.13)
                ForEach(0..<7, id: \.self) { i in
                    Rectangle().fill(Color(hex: 0xefe4cc)).frame(width: 5, height: h * 0.04)
                        .position(x: w * (0.12 + 0.05 * Double(i)), y: h * 0.06)
                }
                // Tiers and tunics drawn once; only the heads and waving arms redraw, 4 times a second,
                // and only while the race is on.
                Canvas { ctx, sz in
                    CRStands.crowd(ctx, sz) { x, y, r, k in
                        let hue = [0xd8443a, 0x3f7fd0, 0x3f9a4a, 0xf1ece0, 0x9a6a3a, 0x6b5a8a][(k * 7 + r * 3) % 6]
                        ctx.fill(Path(roundedRect: CGRect(x: x - 5, y: y + 9, width: 10, height: 9), cornerRadius: 3),
                                 with: .color(Color(hex: UInt(hue))))
                    } row: { y, r in
                        ctx.fill(Path(CGRect(x: 0, y: y, width: sz.width, height: sz.height * 0.04)),
                                 with: .color(Color(hex: r.isMultiple(of: 2) ? 0xcdb38a : 0xbfa478)))
                    }
                }
                GameClock(paused: paused || LudusMotion.reduced, fps: 4) { date in
                    let beat = Int(date.timeIntervalSinceReferenceDate * 4)
                    Canvas { ctx, sz in
                        let skin = GraphicsContext.Shading.color(Color(hex: 0xe2b48a))
                        CRStands.crowd(ctx, sz) { x, y, r, k in
                            let up = (k * 13 + r * 7 + beat) % 9 == 0
                            ctx.fill(Path(ellipseIn: CGRect(x: x - 4, y: y + (up ? -1 : 2), width: 8, height: 8)), with: skin)
                            if up {
                                ctx.fill(Path(CGRect(x: x - 6, y: y - 4, width: 2, height: 8)), with: skin)
                                ctx.fill(Path(CGRect(x: x + 4, y: y - 4, width: 2, height: 8)), with: skin)
                            }
                        } row: { _, _ in }
                    }
                }
                HStack(spacing: 0) {
                    ForEach(0..<16, id: \.self) { i in
                        ForumTriangle().fill(Color(hex: crTeams[i % 4].hex)).frame(height: 18).rotationEffect(.degrees(180))
                    }
                }
                .frame(width: w).position(x: w / 2, y: h * 0.09)
            }
        }
    }
}
