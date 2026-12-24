import SwiftUI

// MARK: - Scriptorium  (Word Wizards · spell by sound)   GameID .scrollCatcher (laurels kept)
//
// A spelling game about which LETTERS spell each SOUND. A word is spoken (with its picture, or a
// sentence when the sound alone can't tell — knight / night). Its sound boxes appear on the page —
// /k/ /ā/ /k/ for cake — and for each sound a wave of vellum tiles drifts down offering that
// sound's competing spellings (a_e · ai · ay · eigh). Tap the right one: it flies into its box and
// the word is written letter by letter, the illuminated initial gilding as it goes; a finished word
// is rolled up and added to the scroll rack on the desk.
//
// Hands are never punished: a tile that falls costs nothing — the wave just comes again (and after
// two in a row it falls slower, the right tile glowing). A WRONG tap is the only miss (a heart from
// Gradus II): the right tile glows, a card shows the spelling in the word with its one-line rule
// ("ay at the end of a word: day, say, play"), and the wave comes again to be caught (unpaid).
// Hearing is always free: tap the picture to hear the word, a sound box to hear its sound.
// Pay is 1 per wave caught first time.
//
// Continuous difficulty (GameKit `d`), content kinds faded in by `tier` with older kinds as review:
//   I   (d 1) CVC words with pictures — every sound is a wave; the decoy is a different SOUND
//             (cat: a vs o), so the child listens; 2 tiles
//   III (d 3) digraphs and c / k / ck, ch / tch, ll / ss — the first real spelling choices
//   V   (d 5) long-vowel spellings: ai/ay/a_e, ee/ea/y, i_e/igh/y/ie, oa/ow/o_e, oo/ue/ew, ea=/ĕ/
//   VII (d 7) -tion / -sion / -ssion / -cian, doubling before -ing/-ed (hopping vs hoping), soft c/g, dge
//   IX  (d 9) ph, rh, -ough/-augh, silent letters (kn, gn, wr, mb, gh, st), homophones by sentence
// Tiles 2 → 4 (by d 5.5). Below d 3 every sound of the word is a wave; by d 4.5 only the word's
// FOCUS sounds are (the rest the quill writes itself), so the hard part is what gets practised.
// A wave's sound label (/ā/) shows only when every tile spells that sound — when the decoys are
// other sounds (Level I) the box shows an ear instead, so the label never gives the answer away.
// Fall time 8 s → 4 s (d 10.5). LUDUS_SELFCHECK verifies every word's segmentation and waves.

// MARK: - Sounds

private struct SCSound {
    let label: String
    var vowel = false
    var short = false
    /// The spellings that compete for this sound, each with the difficulty it can first appear at.
    var contest: [(String, Double)] = []
}

private let scSounds: [String: SCSound] = {
    var s: [String: SCSound] = [:]
    for c in ["b", "d", "p", "t", "v", "w", "y", "z", "th", "ng", "sh", "ks"] { s[c] = SCSound(label: "/\(c)/") }
    s["g"] = SCSound(label: "/g/", contest: [("g", 1), ("gh", 9)])
    s["h"] = SCSound(label: "/h/", contest: [("h", 1), ("wh", 9)])
    s["j"] = SCSound(label: "/j/", contest: [("j", 1), ("g", 7), ("dge", 7), ("ge", 7)])
    s["k"] = SCSound(label: "/k/", contest: [("c", 1), ("k", 3), ("ck", 3)])
    s["l"] = SCSound(label: "/l/", contest: [("l", 1), ("ll", 3)])
    s["m"] = SCSound(label: "/m/", contest: [("m", 1), ("mb", 9)])
    s["n"] = SCSound(label: "/n/", contest: [("n", 1), ("kn", 9), ("gn", 9)])
    s["r"] = SCSound(label: "/r/", contest: [("r", 1), ("wr", 9), ("rh", 9)])
    s["s"] = SCSound(label: "/s/", contest: [("s", 1), ("ss", 3), ("c", 7)])
    s["f"] = SCSound(label: "/f/", contest: [("f", 1), ("ff", 3), ("ph", 9)])
    s["ch"] = SCSound(label: "/ch/", contest: [("ch", 1), ("tch", 3)])
    for v in ["ă", "ĭ", "ŏ", "ŭ"] { s[v] = SCSound(label: "/\(v)/", vowel: true, short: true) }
    s["ĕ"] = SCSound(label: "/ĕ/", vowel: true, short: true, contest: [("e", 1)])
    s["ā"] = SCSound(label: "/ā/", vowel: true, contest: [("a_e", 5), ("ai", 5), ("ay", 5), ("eigh", 5), ("a", 5)])
    s["ē"] = SCSound(label: "/ē/", vowel: true, contest: [("ee", 5), ("ea", 5), ("e_e", 5), ("y", 5), ("e", 5)])
    s["ī"] = SCSound(label: "/ī/", vowel: true, contest: [("i_e", 5), ("igh", 5), ("y", 5), ("ie", 5), ("i", 5)])
    s["ō"] = SCSound(label: "/ō/", vowel: true, contest: [("o_e", 5), ("oa", 5), ("ow", 5), ("o", 5)])
    s["oo"] = SCSound(label: "/oo/", vowel: true, contest: [("oo", 5), ("ue", 5), ("u_e", 5), ("ew", 5), ("u", 5)])
    s["yoo"] = SCSound(label: "/yoo/", vowel: true)
    s["er"] = SCSound(label: "/er/", vowel: true)
    s["ə"] = SCSound(label: "/ə/", vowel: true)
    s["əl"] = SCSound(label: "/əl/", vowel: true)
    s["aw"] = SCSound(label: "/aw/", vowel: true, contest: [("aw", 9), ("au", 9), ("augh", 9), ("ough", 9)])
    s["awf"] = SCSound(label: "/awf/", vowel: true, contest: [("ough", 9), ("off", 9), ("auf", 9)])
    s["ŭf"] = SCSound(label: "/ŭf/", vowel: true, contest: [("ough", 9), ("uff", 9), ("uf", 9)])
    s["air"] = SCSound(label: "/air/", vowel: true, contest: [("air", 9), ("are", 9), ("ear", 9)])
    s["eer"] = SCSound(label: "/eer/", vowel: true, contest: [("eer", 9), ("ear", 9), ("ere", 9)])
    s["shun"] = SCSound(label: "/shun/", contest: [("tion", 7), ("sion", 7), ("ssion", 7), ("cian", 7)])
    s["zhun"] = SCSound(label: "/zhun/", contest: [("sion", 7), ("tion", 7)])
    return s
}()

// MARK: - Words

/// One sound of a word and how this word spells it. `focus` sounds are the word's lesson (always a
/// wave); `alts` are extra wrong spellings for this spot (hopping: p); `rule` names a rule in `scRuleIDs`.
private struct SCSeg: Hashable {
    let sound: String
    let spell: String
    var focus = false
    var alts: [String] = []
    var rule: String?
}

private struct SCWord: Hashable {
    let text: String
    let emoji: String          // "" = no picture (the sentence carries it)
    let segs: [SCSeg]
    var sentence: String?      // shown with a blank and spoken — homophones and hard-to-picture words
    var pair: String?          // the homophone a decoy must build (checked)
    var note: String?          // the miss card's line for this word (homophone meanings)
}

/// Parses "k:c* ā:a_e* k" — `sound[:spelling][*][/alt,alt][@rule]`, spelling defaults to the sound.
private func w(_ text: String, _ emoji: String, _ spec: String, say: String? = nil, pair: String? = nil, note: String? = nil) -> SCWord {
    let segs = spec.split(separator: " ").map { tok -> SCSeg in
        var t = String(tok)
        var rule: String?
        if let at = t.firstIndex(of: "@") { rule = String(t[t.index(after: at)...]); t = String(t[..<at]) }
        var alts: [String] = []
        if let sl = t.firstIndex(of: "/") { alts = t[t.index(after: sl)...].split(separator: ",").map(String.init); t = String(t[..<sl]) }
        var focus = false
        if t.hasSuffix("*") { focus = true; t.removeLast() }
        let parts = t.split(separator: ":", maxSplits: 1).map(String.init)
        return SCSeg(sound: parts[0], spell: parts.count > 1 ? parts[1] : parts[0], focus: focus, alts: alts, rule: rule)
    }
    return SCWord(text: text, emoji: emoji, segs: segs, sentence: say, pair: pair, note: note)
}

/// Writes spellings out as a word. A split spelling (a_e) puts its second part after the NEXT
/// sound: c · a_e · k → "cake". Returns the word and, per letter, the index of the sound that wrote it.
private func scBuild(_ spells: [String]) -> (String, [Int]) {
    var out: [Character] = [], owner: [Int] = []
    var pending: (String, Int)?
    for (i, sp) in spells.enumerated() {
        let parts = sp.split(separator: "_", omittingEmptySubsequences: false).map(String.init)
        for c in parts[0] { out.append(c); owner.append(i) }
        if let p = pending { for c in p.0 { out.append(c); owner.append(p.1) }; pending = nil }
        if parts.count > 1 { pending = (parts[1], i) }
    }
    if let p = pending { for c in p.0 { out.append(c); owner.append(p.1) } }
    return (String(out), owner)
}

// I — CVC with pictures. Every sound waves at the start (decoys are other sounds).
private let scCVC: [SCWord] = [
    w("cat", "🐱", "k:c* ă:a* t"), w("dog", "🐶", "d ŏ:o* g"), w("sun", "☀️", "s ŭ:u* n"),
    w("pig", "🐷", "p ĭ:i* g"), w("nut", "🥜", "n ŭ:u* t"), w("hat", "🎩", "h ă:a* t"),
    w("bed", "🛏️", "b ĕ:e* d"), w("pen", "🖊️", "p ĕ:e* n"), w("ten", "🔟", "t ĕ:e* n"),
    w("map", "🗺️", "m ă:a* p"), w("bat", "🦇", "b ă:a* t"), w("hen", "🐔", "h ĕ:e* n"),
    w("web", "🕸️", "w ĕ:e* b"), w("net", "🥅", "n ĕ:e* t"), w("cup", "🥤", "k:c* ŭ:u* p"),
    w("bug", "🐛", "b ŭ:u* g"), w("rat", "🐀", "r ă:a* t"), w("pin", "📌", "p ĭ:i* n"),
    w("log", "🪵", "l ŏ:o* g"), w("van", "🚐", "v ă:a* n"), w("leg", "🦵", "l ĕ:e* g"),
    w("can", "🥫", "k:c* ă:a* n"), w("hut", "🛖", "h ŭ:u* t"), w("mug", "☕️", "m ŭ:u* g"),
]

// III — digraphs, c / k / ck, ch / tch, ll / ss.
private let scDigraphs: [SCWord] = [
    w("duck", "🦆", "d ŭ:u k:ck*"), w("sock", "🧦", "s ŏ:o k:ck*"), w("lock", "🔒", "l ŏ:o k:ck*"),
    w("kid", "🧒", "k:k* ĭ:i d"), w("king", "🤴", "k:k* ĭ:i ng"), w("clock", "⏰", "k:c* l ŏ:o k:ck*"),
    w("crab", "🦀", "k:c* r ă:a b"), w("truck", "🚚", "t r ŭ:u k:ck*"), w("brick", "🧱", "b r ĭ:i k:ck*"),
    w("milk", "🥛", "m ĭ:i l k:k*"), w("mask", "🎭", "m ă:a s k:k*"), w("ship", "🚢", "sh* ĭ:i p"),
    w("fish", "🐟", "f ĭ:i sh*"), w("shell", "🐚", "sh ĕ:e l:ll*"), w("dish", "🍽️", "d ĭ:i sh*"),
    w("brush", "🖌️", "b r ŭ:u sh*"), w("chick", "🐥", "ch* ĭ:i k:ck*"), w("lunch", "🍱", "l ŭ:u n ch*"),
    w("witch", "🧙‍♀️", "w ĭ:i ch:tch*"), w("bath", "🛁", "b ă:a th*"), w("bell", "🔔", "b ĕ:e l:ll*"),
    w("doll", "🪆", "d ŏ:o l:ll*"), w("kiss", "💋", "k:k ĭ:i s:ss*"), w("dress", "👗", "d r ĕ:e s:ss*"),
    w("hill", "⛰️", "h ĭ:i l:ll*"), w("chess", "♟️", "ch ĕ:e s:ss*"),
]

// V — long-vowel spellings (and ea saying /ĕ/).
private let scLongVowels: [SCWord] = [
    w("cake", "🍰", "k:c ā:a_e* k"), w("snake", "🐍", "s n ā:a_e* k"), w("lake", "🏞️", "l ā:a_e* k"),
    w("skate", "⛸️", "s k ā:a_e* t"), w("grapes", "🍇", "g r ā:a_e* p s"), w("train", "🚂", "t r ā:ai* n"),
    w("rain", "🌧️", "r ā:ai* n"), w("snail", "🐌", "s n ā:ai* l"), w("chain", "⛓️", "ch ā:ai* n"),
    w("paint", "🎨", "p ā:ai* n t"), w("say", "🗣️", "s ā:ay*"),
    w("play", "🎮", "p l ā:ay*", say: "Let's play a game."),
    w("tree", "🌳", "t r ē:ee*"), w("sheep", "🐑", "sh ē:ee* p"), w("teeth", "🦷", "t ē:ee* th"),
    w("three", "3️⃣", "th r ē:ee*"), w("bee", "🐝", "b ē:ee*"), w("leaf", "🍃", "l ē:ea* f"),
    w("peach", "🍑", "p ē:ea* ch"), w("jeans", "👖", "j ē:ea* n z:s"),
    w("puppy", "🐶", "p ŭ:u p:pp ē:y*"), w("candy", "🍬", "k:c ă:a n d ē:y*"), w("baby", "👶", "b ā:a b ē:y*"),
    w("bunny", "🐰", "b ŭ:u n:nn ē:y*"),
    w("kite", "🪁", "k ī:i_e* t"), w("bike", "🚲", "b ī:i_e* k"), w("five", "5️⃣", "f ī:i_e* v"),
    w("nine", "9️⃣", "n ī:i_e* n"), w("smile", "😊", "s m ī:i_e* l"), w("slide", "🛝", "s l ī:i_e* d"),
    w("flight", "✈️", "f l ī:igh* t"), w("fly", "🪰", "f l ī:y*"), w("cry", "😢", "k:c r ī:y*"),
    w("spy", "🕵️", "s p ī:y*"), w("tie", "👔", "t ī:ie*"),
    w("boat", "⛵️", "b ō:oa* t"), w("goat", "🐐", "g ō:oa* t"), w("soap", "🧼", "s ō:oa* p"),
    w("toast", "🍞", "t ō:oa* s t"), w("bone", "🦴", "b ō:o_e* n"), w("home", "🏠", "h ō:o_e* m"),
    w("globe", "🌍", "g l ō:o_e* b"), w("rope", "🪢", "r ō:o_e* p"), w("snow", "❄️", "s n ō:ow*"),
    w("window", "🪟", "w ĭ:i n d ō:ow*"), w("yellow", "🟡", "y ĕ:e l:ll ō:ow*"),
    w("moon", "🌙", "m oo:oo* n"), w("spoon", "🥄", "s p oo:oo* n"), w("boot", "👢", "b oo:oo* t"),
    w("stew", "🍲", "s t oo:ew*"), w("screw", "🔩", "s k:c r oo:ew*"),
    w("glue", "", "g l oo:ue*", say: "Glue the paper to the card."),
    w("feather", "🪶", "f ĕ:ea* th er"), w("heavy", "🏋️", "h ĕ:ea* v ē:y"),
]

// VII — -tion / -sion / -ssion / -cian, doubling before -ing / -ed, soft c and g, dge.
private let scEndings: [SCWord] = [
    w("station", "🚉", "s t ā:a shun:tion*"), w("lotion", "🧴", "l ō:o shun:tion*"),
    w("potion", "🧪", "p ō:o shun:tion*"), w("vacation", "🏖️", "v ā:a k:c ā:a shun:tion*"),
    w("addition", "➕", "ə:a d:dd ĭ:i shun:tion*"), w("subtraction", "➖", "s ə:u b t r ă:a k:c shun:tion*"),
    w("magician", "🪄", "m ə:a j:g ĭ:i shun:cian*"), w("musician", "🎻", "m yoo:u z:s ĭ:i shun:cian*"),
    w("discussion", "🗣️", "d ĭ:i s k:c ŭ:u shun:ssion*", say: "We had a discussion about the book."),
    w("expression", "😜", "ĭ:e ks:x p r ĕ:e shun:ssion*", say: "What a funny expression!"),
    w("vision", "👓", "v ĭ:i zhun:sion*"), w("television", "📺", "t ĕ:e l ə:e v ĭ:i zhun:sion*"),
    w("explosion", "💥", "ĭ:e ks:x p l ō:o zhun:sion*"), w("division", "➗", "d ĭ:i v ĭ:i zhun:sion*"),
    w("hopping", "🐇", "h ŏ:o p:pp*/p@dbl ĭ:i ng", say: "The bunny is hopping.", pair: "hoping"),
    w("hoping", "🤞", "h ō:o p:p*/pp@drop ĭ:i ng", say: "I am hoping for snow.", pair: "hopping"),
    w("running", "🏃", "r ŭ:u n:nn*/n@dbl ĭ:i ng", say: "The dog is running."),
    w("swimming", "🏊", "s w ĭ:i m:mm*/m@dbl ĭ:i ng", say: "We went swimming."),
    w("sitting", "🪑", "s ĭ:i t:tt*/t@dbl ĭ:i ng", say: "The cat is sitting on the chair."),
    w("clapping", "👏", "k:c l ă:a p:pp*/p@dbl ĭ:i ng", say: "Everyone is clapping."),
    w("shopping", "🛒", "sh ŏ:o p:pp*/p@dbl ĭ:i ng", say: "Mom went shopping."),
    w("digging", "⛏️", "d ĭ:i g:gg*/g@dbl ĭ:i ng", say: "The dog is digging a hole."),
    w("stopped", "🛑", "s t ŏ:o p:pp*/p@dbl t:ed", say: "The bus stopped at the corner."),
    w("riding", "🚴", "r ī:i d:d*/dd@drop ĭ:i ng", say: "She is riding her bike."),
    w("smiling", "😊", "s m ī:i l:l*/ll@drop ĭ:i ng", say: "The baby is smiling."),
    w("skating", "⛸️", "s k ā:a t:t*/tt@drop ĭ:i ng", say: "We went skating on the pond."),
    w("dining", "🍽️", "d ī:i n:n*/nn@drop ĭ:i ng", say: "We are dining at a fancy table."),
    w("city", "🏙️", "s:c* ĭ:i t ē:y"), w("face", "🙂", "f ā:a_e s:c*"), w("mice", "🐁", "m ī:i_e s:c*"),
    w("ice", "🧊", "ī:i_e s:c*"), w("dice", "🎲", "d ī:i_e s:c*"), w("pencil", "✏️", "p ĕ:e n s:c* ə:i l"),
    w("circus", "🎪", "s:c* er:ir k:c ə:u s"),
    w("gem", "💎", "j:g* ĕ:e m"), w("germ", "🦠", "j:g* er m"),
    w("cage", "🐦", "k:c ā:a_e j:g*", say: "The bird sang in its cage."), w("page", "📄", "p ā:a_e j:g*"),
    w("bridge", "🌉", "b r ĭ:i j:dge*"), w("badge", "📛", "b ă:a j:dge*"), w("fudge", "🍫", "f ŭ:u j:dge*"),
    w("judge", "👨‍⚖️", "j ŭ:u j:dge*"),
]

// IX — ph, rh, -ough / -augh, silent letters, and homophones told apart by their sentence.
private let scTricky: [SCWord] = [
    w("phone", "📱", "f:ph* ō:o_e n"), w("dolphin", "🐬", "d ŏ:o l f:ph* ĭ:i n"),
    w("elephant", "🐘", "ĕ:e l ə:e f:ph* ə:a n t"), w("trophy", "🏆", "t r ō:o f:ph* ē:y"),
    w("graph", "📈", "g r ă:a f:ph*"), w("alphabet", "🔤", "ă:a l f:ph* ə:a b ĕ:e t"),
    w("rhino", "🦏", "r:rh* ī:i n ō:o"), w("rhyme", "", "r:rh* ī:y m:me", say: "Cat and hat rhyme."),
    w("wrench", "🔧", "r:wr* ĕ:e n ch"), w("wrist", "⌚️", "r:wr* ĭ:i s t", say: "I wear my watch on my wrist."),
    w("knife", "🔪", "n:kn* ī:i_e f"), w("gnome", "", "n:gn* ō:o_e m", say: "The garden gnome has a red hat."),
    w("thumb", "👍", "th ŭ:u m:mb*"), w("climb", "🧗", "k:c l ī:i m:mb*"),
    w("comb", "", "k:c ō:o m:mb*", say: "Comb your hair before school."),
    w("ghost", "👻", "g:gh* ō:o s t"), w("castle", "🏰", "k:c ă:a s:st* əl:le"),
    w("listen", "👂", "l ĭ:i s:st* ə:e n"),
    w("cough", "😷", "k:c awf:ough*"), w("enough", "", "ĭ:e n ŭf:ough*", say: "Is there enough cake for everyone?"),
    w("thought", "💭", "th aw:ough* t"), w("bought", "🛍️", "b aw:ough* t"),
    w("daughter", "👧", "d aw:augh* t er"), w("naughty", "🙈", "n aw:augh* t ē:y"),
    w("knight", "🛡️", "n:kn* ī:igh t", say: "The knight wore shiny armor.", pair: "night",
      note: "knight = a soldier in armor · night = the dark time"),
    w("night", "🌙", "n:n* ī:igh t", say: "The stars shine at night.", pair: "knight",
      note: "night = the dark time · knight = a soldier in armor"),
    w("write", "✍️", "r:wr* ī:i_e t", say: "Write your name at the top.",
      note: "write = put words on paper · right = correct, or not left · rite = a ceremony"),
    w("right", "➡️", "r:r* ī:igh* t", say: "Turn right at the big tree.",
      note: "right = not left, or correct · write = put words on paper · rite = a ceremony"),
    w("sea", "🌊", "s ē:ea*", say: "We swam in the sea.", pair: "see", note: "sea = the ocean · see = look with your eyes"),
    w("see", "👀", "s ē:ee*", say: "I can see the moon.", pair: "sea", note: "see = look with your eyes · sea = the ocean"),
    w("eight", "8️⃣", "ā:eigh* t", say: "A spider has eight legs.", pair: "ate", note: "eight = the number 8 · ate = had food"),
    w("ate", "🍽️", "ā:a_e* t", say: "We ate pizza for lunch.", pair: "eight", note: "ate = had food · eight = the number 8"),
    w("pear", "🍐", "p air:ear*", say: "I ate a juicy pear.", pair: "pair", note: "pear = a fruit · pair = two that go together"),
    w("pair", "🧦", "p air:air*", say: "I need a new pair of socks.", pair: "pear", note: "pair = two that go together · pear = a fruit"),
    w("bear", "🐻", "b air:ear*", say: "The bear ate the honey.", pair: "bare", note: "bear = the animal · bare = with nothing on"),
    w("tail", "🐕", "t ā:ai* l", say: "The dog wagged its tail.", pair: "tale", note: "tail = what a dog wags · tale = a story"),
    w("tale", "📖", "t ā:a_e* l", say: "Grandpa told us a tale.", pair: "tail", note: "tale = a story · tail = what a dog wags"),
    w("mail", "📬", "m ā:ai* l", say: "A letter came in the mail.", pair: "male", note: "mail = letters and packages · male = a boy or man"),
    w("sail", "⛵️", "s ā:ai* l", say: "The wind filled the sail.", pair: "sale", note: "sail = cloth that catches the wind · sale = selling cheap"),
    w("sale", "🏷️", "s ā:a_e* l", say: "The toys are on sale.", pair: "sail", note: "sale = selling cheap · sail = cloth that catches the wind"),
    w("meat", "🥩", "m ē:ea* t", say: "The lion eats meat.", pair: "meet", note: "meat = food from animals · meet = get together"),
    w("meet", "🤝", "m ē:ee* t", say: "Nice to meet you!", pair: "meat", note: "meet = get together · meat = food from animals"),
    w("hole", "🕳️", "h:h* ō:o_e* l", say: "The rabbit dug a hole.", pair: "whole", note: "hole = an opening · whole = all of it"),
    w("whole", "🍕", "h:wh* ō:o_e l", say: "I ate the whole pizza.", pair: "hole", note: "whole = all of it · hole = an opening"),
    w("blue", "🔵", "b l oo:ue*", say: "The sky is blue.", pair: "blew", note: "blue = the color · blew = what the wind did"),
    w("blew", "🌬️", "b l oo:ew*", say: "The wind blew my hat off.", pair: "blue", note: "blew = what the wind did · blue = the color"),
    w("knot", "🪢", "n:kn* ŏ:o t", say: "Tie a knot in the rope.", pair: "not", note: "knot = a tie in a rope · not = no"),
    w("hair", "💇", "h air:air*", say: "She brushed her long hair.", pair: "hare", note: "hair = grows on your head · hare = a wild animal like a big rabbit"),
    w("hare", "🐇", "h air:are*", say: "The hare raced the tortoise.", pair: "hair", note: "hare = a wild animal like a big rabbit · hair = grows on your head"),
    w("deer", "🦌", "d eer:eer*", say: "A deer ran into the woods.", pair: "dear", note: "deer = the animal · dear = loved"),
    w("dear", "💌", "d eer:ear*", say: "Dear Grandma, thank you!", pair: "deer", note: "dear = loved · deer = the animal"),
    w("through", "🪟", "th r oo:ough*", say: "The ball flew through the window.", pair: "threw",
      note: "through = in one side and out the other · threw = tossed"),
]

private let scDecks: [[SCWord]] = [scCVC, scDigraphs, scLongVowels, scEndings, scTricky]
private let scTierStarts: [Double] = [1, 3, 5, 7, 9]

// MARK: - Rules (one line each, shown on a miss)

private let scRules: [String: String] = [
    "c|k": "c usually spells /k/ before a, o, u or a consonant: cat, cup, clock",
    "k|k": "k before e, i or y, or after a consonant or long vowel: kid, milk, cake",
    "ck|k": "ck right after a short vowel: duck, sock, chick",
    "ch|ch": "ch at the start, or after a consonant or long vowel: chick, lunch, peach",
    "tch|ch": "tch right after a short vowel: witch, match, catch",
    "ll|l": "ll after a short vowel at the end of a short word: bell, doll, hill",
    "ss|s": "ss after a short vowel at the end of a short word: kiss, dress, chess",
    "c|s": "Here /s/ is spelled c — c says /s/ before e, i or y: city, face, pencil",
    "ph|f": "ph says /f/ in words from Greek: phone, dolphin, graph",
    "g|j": "Here /j/ is spelled g — g can say /j/ before e, i or y: gem, germ, cage",
    "dge|j": "dge right after a short vowel: bridge, badge, fudge",
    "a_e|ā": "a_e — the silent e makes a say its name: cake, lake, snake",
    "ai|ā": "ai in the middle of a word — a_e is too, so learn which: rain, snail, paint",
    "ay|ā": "ay at the end of a word: day, say, play",
    "eigh|ā": "eigh says /ā/ in a few words: eight, weigh, sleigh",
    "ee|ē": "ee says /ē/: tree, sheep, teeth — learn which words use ee",
    "ea|ē": "ea says /ē/: leaf, peach, jeans — learn which words use ea",
    "y|ē": "y at the end of a longer word says /ē/: baby, candy, puppy",
    "i_e|ī": "i_e — the silent e makes i say its name: kite, bike, smile",
    "igh|ī": "igh says /ī/, often before t: flight, light, night",
    "y|ī": "y at the end of a short word says /ī/: fly, cry, spy",
    "ie|ī": "ie at the end of a few short words: tie, pie, lie",
    "o_e|ō": "o_e — the silent e makes o say its name: bone, home, rope",
    "oa|ō": "oa in the middle of a word — o_e is too, so learn which: boat, goat, soap",
    "ow|ō": "ow at the end of a word: snow, window, yellow",
    "oo|oo": "oo in the middle of a word — u_e is too, so learn which: moon, spoon, boot",
    "ue|oo": "ue and ew both end words — learn which: glue, blue · stew, new",
    "ew|oo": "ew and ue both end words — learn which: stew, screw · glue, blue",
    "ea|ĕ": "ea can say /ĕ/: feather, heavy, bread",
    "e|ĕ": "e is the usual way to spell /ĕ/: bed, ten, web",
    "tion|shun": "tion is the most common way to spell /shun/: station, lotion, addition",
    "ssion|shun": "ssion when the base word ends in ss or mit: discuss → discussion, admit → admission",
    "cian|shun": "cian for a person's job or skill: magician, musician",
    "sion|zhun": "/zhun/ is spelled sion: vision, television, explosion",
    "kn|n": "kn — the k is silent: knife, knot, knee",
    "gn|n": "gn — the g is silent: gnome, gnat, sign",
    "wr|r": "wr — the w is silent: wrench, wrist, write",
    "rh|r": "rh says /r/ in a few words from Greek: rhino, rhyme",
    "mb|m": "mb at the end — the b is silent: thumb, climb, comb",
    "gh|g": "gh — the h is silent: ghost, spaghetti",
    "st|s": "st — the t is silent in a few words: castle, listen, whistle",
    "ough|awf": "ough says /awf/ in cough — learn it",
    "ough|ŭf": "ough says /ŭf/ in enough, rough, tough — learn them",
    "ough|aw": "ough says /aw/ in a few words — learn them: thought, bought, brought",
    "augh|aw": "augh says /aw/ in a few words — learn them: daughter, naughty, caught",
]
private let scRuleIDs: [String: String] = [
    "dbl": "One short vowel + one final consonant: double it before -ing or -ed: hop → hopping",
    "drop": "Silent-e word: drop the e and keep one consonant: hope → hoping",
]

/// The line the miss card shows for sound `i` of `wd`. `specific` is false for the generic fallback.
private func scRule(_ wd: SCWord, _ i: Int) -> (text: String, specific: Bool) {
    if let n = wd.note { return (n, true) }
    let s = wd.segs[i]
    if let id = s.rule, let r = scRuleIDs[id] { return (r, true) }
    if let r = scRules["\(s.spell)|\(s.sound)"] { return (r, true) }
    let label = scSounds[s.sound]?.label ?? "/\(s.sound)/"
    return ("Hear \(label) in \(wd.text)? Write \(s.spell).", false)
}

// MARK: - Waves (pure, so the self-check runs the same code)

/// Words a wrong tile must never spell (a decoy that builds one is dropped).
private let scBlocked: Set<String> = Set("""
shit prick crap fuck bitch piss cum dick suck nig wog jap lez vag bum hell hun damn ass cock cunt fag homo slut tit \
twat wank poo poop pee butt sex nazi kike spic coon dyke wop chink gook spaz turd fart porn crud puss pussy jizz \
boob boobs hoe ho tard rape kill pube dic fuk fuc shat sod git nob knob bra gay
""".split(whereSeparator: { $0 == " " || $0 == "\n" || $0 == "\\" }).map(String.init))

private func scBlockedSwap(_ wd: SCWord, _ i: Int, _ sp: String) -> Bool {
    var spells = wd.segs.map(\.spell); spells[i] = sp
    return scBlocked.contains(scBuild(spells).0)
}

private let scInitialOnly: Set<String> = ["kn", "gn", "wr", "rh", "wh", "gh"]
private let scFinalOnly: Set<String> = ["mb", "ge", "me", "ie", "tion", "sion", "ssion", "cian"]
private let scAfterShort: Set<String> = ["ck", "tch", "dge", "ff", "ll", "ss", "zz", "pp", "tt", "mm", "nn", "gg", "dd", "bb", "rr"]

/// Whether `sp` is a believable wrong spelling at sound `i` (no "ck" starting a word, no a_e at the end…).
private func scValid(_ sp: String, at i: Int, in segs: [SCSeg]) -> Bool {
    let last = i == segs.count - 1
    let sound = segs[i].sound
    if scInitialOnly.contains(sp) && i != 0 { return false }
    if scFinalOnly.contains(sp) && !last { return false }
    if scAfterShort.contains(sp) && (i == 0 || !(scSounds[segs[i - 1].sound]?.short ?? false)) { return false }
    if sp.contains("_") {
        guard i + 2 == segs.count, !(scSounds[segs[i + 1].sound]?.vowel ?? true), !segs[i + 1].spell.contains("_") else { return false }
    }
    if i > 0 && segs[i - 1].spell.contains("_") && (sp.hasSuffix("e") || sp.contains("_")) { return false }
    if sp == "y" && (sound == "ē" || sound == "ī") {
        let vowels = segs.filter { scSounds[$0.sound]?.vowel == true }.count
        if !last || (sound == "ē" && vowels < 2) || (sound == "ī" && vowels > 1) { return false }
    }
    // a long vowel's bare letter (cak, kit, bon) — the classic missing-e slip — but never at the end
    if sp.count == 1 && "aeiou".contains(sp) && scSounds[sound]?.vowel == true && scSounds[sound]?.short == false && last { return false }
    if sp == "g" && sound == "j" && last { return false }
    return true
}

/// Letters for a DIFFERENT sound (Level I's decoys: hear the difference). Never a spelling of the sound.
private let scVowelPool: [String: [String]] = [
    "ă": ["e", "i", "o", "u"], "ĕ": ["o", "u"], "ĭ": ["a", "o", "u"], "ŏ": ["e", "i", "u"], "ŭ": ["a", "e", "i"],
]
private let scNear: [String: [String]] = [
    "b": ["d", "p"], "d": ["b", "t"], "p": ["b", "t"], "t": ["d", "p"], "g": ["d", "b"], "k": ["g", "t"],
    "m": ["n"], "n": ["m"], "f": ["v", "s"], "v": ["f", "w"], "s": ["f", "z"], "z": ["v"], "l": ["r"],
    "r": ["l", "w"], "w": ["r", "v"], "h": ["n", "f"], "j": ["d", "y"], "y": ["w"],
    "sh": ["ch", "s"], "ch": ["sh", "t"], "th": ["f", "t"], "ng": ["n", "m"],
]
private let scFar = "bdfghjlmnprstvwz".map(String.init)
private let scNotFor: [String: Set<String>] = ["j": ["g"], "z": ["s"], "s": ["c", "z"], "k": ["c", "k"]]

private func scDiscrim(_ wd: SCWord, _ i: Int, near: Bool) -> [String] {
    let s = wd.segs[i]
    if let v = scVowelPool[s.sound] { return v.diceShuffled() }
    guard let nearList = scNear[s.sound] else { return [] }
    let bad = (scNotFor[s.sound] ?? []).union([s.spell])
    let inWord = Set(wd.text.map(String.init))
    let far = scFar.filter { !bad.contains($0) && !inWord.contains($0) && !nearList.contains($0) }.diceShuffled()
    let nearOK = nearList.filter { !bad.contains($0) }.diceShuffled()
    if s.sound.count > 1 { return nearOK }        // digraphs: the near sounds only (sh / ch / s)
    return near ? nearOK + far : far + nearOK
}

/// One wave: the right spelling and up to `n − 1` decoys. `pure` = every tile spells this sound
/// (so its /label/ can show without giving the answer away).
private struct SCWave: Hashable {
    let seg: Int
    let tiles: [String]
    let pure: Bool
}

private func scWave(_ wd: SCWord, seg i: Int, d: Double, n: Int, fill: Bool, near: Bool) -> SCWave {
    let s = wd.segs[i]
    var contest: [String] = []
    for c in (scSounds[s.sound]?.contest ?? []).filter({ $0.1 <= d }).map({ $0.0 }) + s.alts where !contest.contains(c) {
        if c != s.spell && (s.alts.contains(c) || scValid(c, at: i, in: wd.segs)) && !scBlockedSwap(wd, i, c) { contest.append(c) }
    }
    var out = Array(contest.diceShuffled().prefix(max(1, n - 1)))
    var pure = !out.isEmpty
    if out.count < n - 1 && (fill || out.isEmpty) {
        for m in scDiscrim(wd, i, near: near) where out.count < n - 1 && m != s.spell && !out.contains(m) && !scBlockedSwap(wd, i, m) {
            out.append(m); pure = false
        }
    }
    return SCWave(seg: i, tiles: ([s.spell] + out).diceShuffled(), pure: pure)
}

/// The waves of a word at difficulty `d`: every sound while `all`, otherwise the focus sounds.
private func scWaveSegs(_ wd: SCWord, all: Bool) -> [Int] {
    let f = wd.segs.indices.filter { wd.segs[$0].focus }
    return all || f.isEmpty ? Array(wd.segs.indices) : f
}

private func scTileCount(_ d: Double) -> Int { Int((2 + 2 * max(0, min(1, (d - 1.6) / (5.5 - 1.6)))).rounded()) }

#if DEBUG
/// Homophone groups: a wrong tile must never build a word that SOUNDS like the target (unless a
/// sentence decides it — those are the point of Gradus IX).
private let scHomophones: [String: Set<String>] = {
    var m: [String: Set<String>] = [:]
    for g in [
    "son sun",
    "rite wright right write",
    "nite night knight",
    "not knot",
    "lite light",
    "site sight cite",
    "sea see",
    "ate eight",
    "tale tail",
    "male mail",
    "sale sail",
    "meet meat mete",
    "hole whole",
    "blue blew",
    "pair pear pare",
    "bare bear",
    "hare hair",
    "deer dear",
    "threw through",
    "rain rein reign",
    "plain plane",
    "made maid",
    "gait gate",
    "waive wave",
    "wait weight",
    "way weigh whey",
    "hay hey",
    "slay sleigh",
    "neigh nay",
    "bee be",
    "tea tee",
    "flea flee",
    "peak peek",
    "beach beech",
    "week weak",
    "heel heal",
    "steel steal",
    "feet feat",
    "seel seal",
    "road rode rowed",
    "toe tow",
    "so sew sow",
    "no know",
    "nose knows noes",
    "rose rows roes",
    "cote coat",
    "bole bowl",
    "roll role",
    "groan grown",
    "moan mown",
    "lone loan",
    "throne thrown",
    "pie pi",
    "tie thai",
    "by bye buy",
    "high hi",
    "eye i",
    "sight site",
    "dye die",
    "plait plate",
    "flour flower",
    "bred bread",
    "wether weather",
    "led lead",
    "red read",
    "rap wrap",
    "ring wring",
    "nit knit",
    "new knew gnu",
    "rime rhyme",
    "ruff rough",
    "tuff tough",
    "doe dough",
    "ought aught",
    "taut taught",
    "nun none",
    "won one",
    "sum some",
    "hour our",
    "cent scent sent",
    "cell sell",
    "mussel muscle",
    "cymbal symbol",
    "phase faze",
    "nome gnome",
    "lam lamb",
    "nee knee",
    "nock knock",
    "naught nought",
    "fir fur",
    "heard herd",
    "hymn him",
    "in inn",
    "jeans genes",
    "kernel colonel",
    "morning mourning",
    "pail pale",
    "pause paws",
    "pole poll",
    "prey pray",
    "principal principle",
    "sees seas seize",
    "stair stare",
    "stake steak",
    "tacks tax",
    "there their",
    "toad towed",
    "vain vane vein",
    "wear where",
    "which witch",
    "wood would",
    "yolk yoke",
    "chews choose",
    "dew due do",
    "two to too",
    "four for fore",
    "ad add",
    "cot caught",
    "bus buss",
    "rack wrack",
    "rest wrest",
    "wrote rote",
    "rung wrung",
    "knead need",
    "ruff rough",
    "tuff tough",
    "cheap cheep",
    "creak creek",
    "dual duel",
    "fair fare",
    "flew flu flue",
    "grate great",
    "hall haul",
    "heir air",
    "hole whole",
    "idle idol",
    "knight night",
    "lessen lesson",
    "mane main",
    "meddle medal",
    "might mite",
    "mind mined",
    "pain pane",
    "peace piece",
    "peal peel",
    "plum plumb",
    "real reel",
    "ring wring",
    "sole soul",
    "stairs stares",
    "suite sweet",
    "tide tied",
    "toad towed",
    "vial vile",
    "wade weighed",
    "waist waste",
    "ware wear where",
    "weak week"
    ] {
        let set = Set(g.split(separator: " ").map(String.init))
        for x in set { m[x, default: []].formUnion(set.subtracting([x])) }
    }
    return m
}()

/// LUDUS_SELFCHECK=1: every word's sounds spell it; every wave at every difficulty has exactly one right
/// tile, unique tiles, 2+ tiles; a wrong tile never builds the word, a homophone (unless a sentence
/// decides it) or another game word; homophone pairs are really offered; every focus sound has a rule
/// and every sound speaks.
@MainActor private func scSelfCheck() {
    var problems: [String] = []
    let all = scDecks.flatMap { $0 }
    let texts = Set(all.map(\.text))
    if texts.count != all.count { problems.append("duplicate words") }
    for (t, deck) in scDecks.enumerated() {
        for wd in deck {
            let (built, owner) = scBuild(wd.segs.map(\.spell))
            if built != wd.text { problems.append("\(wd.text) builds \(built)") }
            if owner.count != wd.text.count { problems.append("\(wd.text) owners") }
            if wd.text.contains(where: { !("a"..."z").contains($0) }) { problems.append("\(wd.text) chars") }
            if wd.emoji.isEmpty && wd.sentence == nil { problems.append("\(wd.text) no picture or sentence") }
            if let s = wd.sentence, !s.lowercased().contains(wd.text) { problems.append("\(wd.text) not in its sentence") }
            if t == 0 && (wd.segs.count != 3 || wd.segs.contains { $0.spell.count != 1 }) { problems.append("\(wd.text) not CVC") }
            for s in wd.segs {
                if scSounds[s.sound] == nil { problems.append("\(wd.text) unknown sound \(s.sound)") }
                if LibraryVoice.phonics[s.sound.lowercased()] == nil { problems.append("\(wd.text) can't say /\(s.sound)/") }
                if let r = s.rule, scRuleIDs[r] == nil { problems.append("\(wd.text) rule \(r)") }
            }
            // A focus sound with real rival spellings needs a real rule (a pure sound-discrimination miss
            // gets the plain "Hear /ă/ in cat? Write a.").
            for i in wd.segs.indices where wd.segs[i].focus && !scRule(wd, i).specific
                && (!wd.segs[i].alts.isEmpty || (scSounds[wd.segs[i].sound]?.contest ?? []).contains { $0.0 != wd.segs[i].spell }) {
                problems.append("\(wd.text) no rule for \(wd.segs[i].spell)")
            }
            // Every wrong tile that could ever fall at each spot.
            var pairSeen = false
            for i in wd.segs.indices {
                let s = wd.segs[i]
                var cands: [(String, Bool)] = (scSounds[s.sound]?.contest ?? []).map { ($0.0, true) } + s.alts.map { ($0, true) }
                cands += scDiscrim(wd, i, near: true).map { ($0, false) }
                for (c, isContest) in cands where c != s.spell {
                    if isContest && !s.alts.contains(c) && !scValid(c, at: i, in: wd.segs) { continue }
                    var sp = wd.segs.map(\.spell); sp[i] = c
                    let alt = scBuild(sp).0
                    if alt == wd.text { problems.append("\(wd.text): \(c) also spells it") }
                    if scBlocked.contains(alt) { continue }        // filtered out of every wave (checked below)
                    if alt == wd.pair { pairSeen = true }
                    if wd.sentence == nil && (scHomophones[wd.text] ?? []).contains(alt) { problems.append("\(wd.text): \(c) builds homophone \(alt)") }
                    if wd.sentence == nil && isContest && texts.contains(alt) { problems.append("\(wd.text): \(c) builds \(alt)") }
                }
            }
            if let p = wd.pair, !pairSeen { problems.append("\(wd.text): pair \(p) never offered") }
            // The waves themselves, across the difficulties the word can appear at.
            var d = scTierStarts[t]
            while d <= 11 {
                let n = scTileCount(d)
                for allWave in d < 4.5 ? [true, false] : [false] {
                    for i in scWaveSegs(wd, all: allWave) {
                        for _ in 0..<12 {
                            let wv = scWave(wd, seg: i, d: d, n: n, fill: allWave, near: d >= 2.5)
                            let right = wd.segs[i].spell
                            if wv.tiles.filter({ $0 == right }).count != 1 { problems.append("\(wd.text)[\(i)] right ×\(wv.tiles.filter { $0 == right }.count)") }
                            if Set(wv.tiles).count != wv.tiles.count { problems.append("\(wd.text)[\(i)] dup tiles \(wv.tiles)") }
                            if wv.tiles.count < 2 { problems.append("\(wd.text)[\(i)] d\(d) only \(wv.tiles)") }
                            if wv.tiles.count > 4 { problems.append("\(wd.text)[\(i)] too many") }
                            if wv.tiles.contains(where: { scBlockedSwap(wd, i, $0) }) { problems.append("\(wd.text)[\(i)] blocked word") }
                        }
                    }
                }
                d += 0.5
            }
        }
    }
    let unique = Array(NSOrderedSet(array: problems)) as? [String] ?? problems
    print("SCRIPTORIUM SELFCHECK: \(unique.isEmpty ? "OK (\(all.count) words)" : unique.joined(separator: " | "))")
}
#endif

// MARK: - Model

private struct SCTile {
    let text: String
    let right: Bool
    /// Where it is, as a share of the play area (not points), so turning the iPad keeps the wave
    /// falling: its column in the row, and how far down the fall (0 under the page, 1 at the desk).
    let slot: Int
    var prog: CGFloat = 0
    var delay: Double
    let sway: Double
    var state: State = .falling
    var t: CGFloat = 0                 // progress of the current state's animation
    var from: CGPoint = .zero, to: CGPoint = .zero
    enum State { case falling, flying, wrong, fading, frozen }
}
private struct SCSpark { var x, y, vx, vy, life: CGFloat; let glyph: String; let size: CGFloat }

/// What the miss card shows.
private struct SCLesson: Equatable {
    let spell: String
    let marked: String          // the word with this sound's letters *starred*
    let rule: String
}

@MainActor
private final class ScriptModel: ArcadeModel {
    @Published var word = scCVC[0]
    @Published var owner: [Int] = []
    @Published var filled = 0                  // sounds written, in order
    @Published var waves: [Int: SCWave] = [:]  // this word's waves by sound index
    @Published var wordID = 0
    @Published var done = false
    @Published var lesson: SCLesson?
    @Published var scrolls = 0                 // words written this run (the rack fills)
    @Published var hush = false                // wave cue still being said (box shows a quill)

    var boxFrames: [Int: CGRect] = [:]
    var panelBottom: CGFloat = 270

    // Frame-loop state (the Canvas redraws every frame).
    private(set) var tiles: [SCTile] = []
    private(set) var sparks: [SCSpark] = []
    private(set) var glow = false
    private(set) var tileW: CGFloat = 70
    private(set) var tileFont: CGFloat = 30
    /// The wave's row: how many columns, and the longest spelling (sets the tile width).
    private var cols = 1, longest: CGFloat = 1
    private let gap: CGFloat = 20
    var tileH: CGFloat { min(64, tileW * 0.74) }
    private(set) var size: CGSize = .zero
    private var lastTick: Date?
    private var gen = 0
    private var recent: [String] = []
    private var missRun = 0
    private var paid = true                    // this wave still pays (not a re-catch after a lesson)
    private var waveNo = 0, botWave = -1
    var floorY: CGFloat { size.height - max(84, size.height * 0.11) }

    init() {
        super.init(key: GameID.scrollCatcher.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { scSelfCheck() } }
        #endif
    }

    /// About 75 s a level for a child: ~4.5 s a letter at I → 7 s by VI: 12, then 10 from IV (55–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 12 : 10 }

    override func onBegin() {
        if score == 0 && progress == 0 { scrolls = 0 }
        tiles.removeAll(); sparks.removeAll()
        lastTick = nil; missRun = 0; lesson = nil
        newWord()
    }

    private func later(_ t: Double, _ f: @escaping (ScriptModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f(self)
        }
    }

    private func newWord() {
        gen += 1
        let deck = scDecks[tier(scTierStarts)]
        let fresh = deck.filter { !recent.contains($0.text) }
        let wd = (fresh.isEmpty ? deck : fresh).dicePick()!
        recent = Array((recent + [wd.text]).suffix(8))
        let all = !chance(1, from: 3, to: 4.5)
        let n = scTileCount(d)
        var wv: [Int: SCWave] = [:]
        for i in scWaveSegs(wd, all: all) {
            wv[i] = scWave(wd, seg: i, d: d, n: n, fill: all, near: chance(1, from: 2, to: 3.5))
        }
        word = wd
        owner = scBuild(wd.segs.map(\.spell)).1
        waves = wv
        filled = 0; done = false; lesson = nil; tiles.removeAll()
        wordID += 1
        let g = gen
        LibraryVoice.say(cueText, rate: wd.sentence == nil ? 0.38 : 0.42) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            self.advance()
        }
    }

    private var cueText: String { word.sentence.map { "\(word.text). \($0)" } ?? word.text }

    /// Hearing is free: the word (with its sentence) again.
    func sayWord() { LibraryVoice.say(cueText, rate: word.sentence == nil ? 0.38 : 0.42) }
    func saySound(_ i: Int) {
        guard word.segs.indices.contains(i) else { return }
        LibraryVoice.say("/\(word.segs[i].sound)/")
    }

    /// The quill writes the sounds that aren't waves, one by one, then the next wave falls.
    private func advance() {
        if filled >= word.segs.count { finishWord(); return }
        if waves[filled] == nil {
            withAnimation(.easeOut(duration: 0.2)) { filled += 1 }
            Sfx.play(.tick)
            later(0.28) { $0.advance() }
            return
        }
        startWave()
    }

    private func startWave() {
        gen += 1
        tiles.removeAll()
        hush = true
        let i = filled
        later(0.15) { m in
            LibraryVoice.say("/\(m.word.segs[i].sound)/") { [weak m] in
                guard let m, m.phase == .playing, m.filled == i, m.tiles.isEmpty, m.lesson == nil else { return }
                m.hush = false
                m.spawn()
            }
        }
    }

    private func spawn() {
        guard let wv = waves[filled], size.width > 0 else { return }
        let n = wv.tiles.count
        cols = n
        longest = CGFloat(wv.tiles.map(\.count).max() ?? 1)
        sizeTiles()
        let slots = (0..<n).diceShuffled()
        tiles = wv.tiles.enumerated().map { k, s in
            SCTile(text: s, right: s == word.segs[filled].spell, slot: slots[k],
                   delay: Double(slots[k]) * 0.18 + Double.random(in: 0...0.25), sway: Double.random(in: 0...6.28))
        }
        waveNo += 1
        glow = missRun >= 2
    }

    /// Tile size for this wave's row across the current width.
    private func sizeTiles() {
        let n = CGFloat(cols)
        tileW = min(max(70, 34 + longest * 17), (size.width - 28 - gap * (n - 1)) / n)
        tileFont = min(32, (tileW - 18) / max(1.6, longest * 0.6))
    }

    /// Where a falling tile is in points, from its column and fall progress in today's geometry.
    private func tileX(_ t: SCTile) -> CGFloat {
        let n = CGFloat(cols)
        let span = n * tileW + (n - 1) * gap
        return (size.width - span) / 2 + tileW / 2 + CGFloat(t.slot) * (tileW + gap)
    }
    private var fallTop: CGFloat { panelBottom + 30 }
    private func tileY(_ t: SCTile) -> CGFloat { fallTop + t.prog * (floorY - fallTop) }

    // MARK: Frame loop

    func step(_ date: Date, size: CGSize) {
        let resized = self.size != size
        self.size = size
        if resized && !tiles.isEmpty { sizeTiles() }
        guard let prev = lastTick else { lastTick = date; return }
        lastTick = date
        let dt = min(max(date.timeIntervalSince(prev), 0), 0.05)
        stepSparks(dt)
        guard phase == .playing else { return }

        var fall = paced(ramp(8.0, 4.0, from: 1, to: 10.5))   // relaxed timing: slower falls
        if missRun >= 2 { fall *= 1.35 }
        var rightFell = false
        for i in tiles.indices {
            switch tiles[i].state {
            case .falling:
                if tiles[i].delay > 0 { tiles[i].delay -= dt; continue }
                tiles[i].prog += CGFloat(dt / fall)
                if tileY(tiles[i]) >= floorY - 20 { tiles[i].state = .fading; tiles[i].t = 0; if tiles[i].right { rightFell = true } }
            case .flying:
                tiles[i].t = min(1, tiles[i].t + CGFloat(dt) / 0.42)
            case .wrong, .fading:
                tiles[i].t = min(1, tiles[i].t + CGFloat(dt) / 0.5)
            case .frozen:
                break
            }
        }
        tiles.removeAll { ($0.state == .fading || $0.state == .flying) && $0.t >= 1 }
        if rightFell { dropped() }
    }

    /// The child's tap (and the bot's) lands here.
    func tap(at p: CGPoint) {
        guard phase == .playing, lesson == nil else { return }
        let h = tileH
        let hit = tiles.indices.filter { i in
            let t = tiles[i]
            guard t.state == .falling, t.delay <= 0 else { return false }
            let c = drawPos(t)
            return abs(p.x - c.x) <= tileW / 2 + 8 && abs(p.y - c.y) <= h / 2 + 10
        }.min { abs(drawPos(tiles[$0]).y - p.y) < abs(drawPos(tiles[$1]).y - p.y) }
        guard let i = hit else { return }
        if tiles[i].right { caughtRight(i) } else { caughtWrong(i) }
    }

    private func caughtRight(_ i: Int) {
        let seg = filled
        let start = drawPos(tiles[i])
        let target = boxFrames[seg].map { CGPoint(x: $0.midX, y: $0.midY) } ?? CGPoint(x: size.width / 2, y: panelBottom - 60)
        tiles[i].state = .flying; tiles[i].t = 0; tiles[i].from = start; tiles[i].to = target
        for k in tiles.indices where k != i { tiles[k].state = .fading; tiles[k].t = 0 }
        burst(at: start, glyph: "✨", n: 6)
        missRun = 0
        let pays = paid
        paid = true
        gen += 1
        DispatchQueue.main.async { [self] in
            if pays { hit() } else { Sfx.play(.pop); Haptics.tap(0.4) }
        }
        later(0.42) { m in
            withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { m.filled = seg + 1 }
            Sfx.play(.tick)
            m.later(0.3) { $0.advance() }
        }
    }

    private func caughtWrong(_ i: Int) {
        tiles[i].state = .wrong; tiles[i].t = 0
        for k in tiles.indices where k != i { tiles[k].state = tiles[k].right ? .frozen : .fading; tiles[k].t = 0 }
        glow = true
        missRun += 1
        paid = false
        botWave = -1
        gen += 1
        let seg = filled
        let s = word.segs[seg]
        let marked = String(word.text.enumerated().map { j, c in owner[j] == seg ? "*\(c)*" : "\(c)" }.joined())
            .replacingOccurrences(of: "**", with: "")
        // A spelling rule only explains a mix-up between spellings of the SAME sound; when the wrong
        // tile was another sound (sh for /ch/), say which sound it is instead.
        let rivals = (scSounds[s.sound]?.contest ?? []).map(\.0) + s.alts
        let rule = rivals.contains(tiles[i].text) || word.note != nil
            ? scRule(word, seg).text
            : "Hear \(scSounds[s.sound]?.label ?? s.sound) in \(word.text)? Write \(s.spell)."
        DispatchQueue.main.async { [self] in
            let last = miss(delay: 2.6)
            withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
                lesson = SCLesson(spell: s.spell, marked: marked, rule: rule)
            }
            LibraryVoice.say(word.text, rate: 0.38)
            if last { return }
            later(3.2) { m in
                withAnimation(.easeOut(duration: 0.2)) { m.lesson = nil }
                m.startWave()
            }
        }
    }

    /// The right tile reached the desk: no heart — the wave just comes again (slower, glowing, after two).
    private func dropped() {
        missRun += 1
        for k in tiles.indices where tiles[k].state == .falling { tiles[k].state = .fading; tiles[k].t = 0 }
        gen += 1
        later(0.6) { $0.startWave() }
    }

    private func finishWord() {
        done = true
        withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { scrolls += 1 }
        Sfx.play(.sparkle)
        burst(at: CGPoint(x: size.width * 0.3, y: panelBottom - 90), glyph: "✨", n: 10)
        LibraryVoice.say(word.text, rate: 0.4)
        later(1.5) { $0.newWord() }
    }

    // MARK: Drawing helpers

    func drawPos(_ t: SCTile) -> CGPoint {
        switch t.state {
        case .flying:
            let e = 1 - pow(1 - t.t, 3)
            let arc = sin(e * .pi) * -60
            return CGPoint(x: t.from.x + (t.to.x - t.from.x) * e, y: t.from.y + (t.to.y - t.from.y) * e + arc)
        default:
            let y = tileY(t)
            return CGPoint(x: tileX(t) + CGFloat(sin(t.sway + y / 46) * 4), y: y)
        }
    }

    private func burst(at p: CGPoint, glyph: String, n: Int) {
        // Reduce Motion: the sparks sit in a small ring where they start and only fade.
        let still = LudusMotion.reduced
        for k in 0..<n {
            if still {
                let a = Double(k) / Double(n) * 2 * .pi
                sparks.append(SCSpark(x: p.x + CGFloat(cos(a)) * 26, y: p.y + CGFloat(sin(a)) * 26, vx: 0, vy: 0, life: 1,
                                      glyph: glyph, size: 18))
                continue
            }
            let a = Double.random(in: 0..<(2 * .pi)), v = Double.random(in: 80...200)
            sparks.append(SCSpark(x: p.x, y: p.y, vx: CGFloat(cos(a) * v), vy: CGFloat(sin(a) * v - 110), life: 1,
                                  glyph: glyph, size: CGFloat.random(in: 16...24)))
        }
    }

    private func stepSparks(_ dt: Double) {
        for i in sparks.indices {
            sparks[i].life -= CGFloat(dt) * 1.3
            if sparks[i].vx != 0 || sparks[i].vy != 0 { sparks[i].vy += CGFloat(300 * dt) }
            sparks[i].x += sparks[i].vx * CGFloat(dt)
            sparks[i].y += sparks[i].vy * CGFloat(dt)
        }
        sparks.removeAll { $0.life <= 0 }
    }

    /// The tiles a child could tap right now (VoiceOver offers each as an action).
    var liveTileTexts: [String] {
        var seen = Set<String>()
        return tiles.filter { $0.state == .falling && $0.delay <= 0 }.map(\.text).filter { seen.insert($0).inserted }
    }
    /// VoiceOver's "Catch …": the same tap a finger makes, on that tile.
    func catchTile(_ text: String) {
        guard let t = tiles.first(where: { $0.state == .falling && $0.delay <= 0 && $0.text == text }) else { return }
        tap(at: drawPos(t))
    }

    /// One decision per wave, like a child: tap the right tile, or a wrong one.
    override func botAct(correct: Bool) {
        let live = tiles.filter { $0.state == .falling && $0.delay <= 0 && tileY($0) > panelBottom + 50 }
        guard botWave != waveNo, lesson == nil, let right = live.first(where: { $0.right }) else { return }
        // Decided once per wave. A wrong wave waits for a wrong tile to come into reach (it never
        // turns into a catch of the right one), and picks among them at random.
        let good = botRoll(waveNo, correct)
        guard let pick = good ? right : live.filter({ !$0.right }).botPick() else { return }
        botWave = waveNo
        tap(at: drawPos(pick))
    }

    func render(_ ctx: inout GraphicsContext) {
        for t in tiles where t.delay <= 0 || t.state != .falling { drawTile(&ctx, t) }
        for s in sparks {
            ctx.opacity = Double(max(0, s.life))
            ctx.draw(Text(s.glyph).font(.system(size: s.size)), at: CGPoint(x: s.x, y: s.y))
        }
        ctx.opacity = 1
    }

    private func drawTile(_ ctx: inout GraphicsContext, _ t: SCTile) {
        let p = drawPos(t)
        var k: CGFloat = 1, alpha: Double = 1
        switch t.state {
        case .flying: k = 1 - t.t * 0.45
        case .fading: alpha = Double(1 - t.t); k = 1 - t.t * 0.2
        case .wrong: alpha = Double(max(0, 1 - t.t * 0.6))
        default: break
        }
        let w = tileW * k, h = tileH * k
        let r = CGRect(x: p.x - w / 2, y: p.y - h / 2, width: w, height: h)
        ctx.opacity = alpha
        let lit = t.right && glow && (t.state == .falling || t.state == .frozen)
        if lit {
            ctx.fill(Path(ellipseIn: r.insetBy(dx: -22, dy: -22)),
                     with: .radialGradient(Gradient(colors: [Color(hex: Lu.gold).opacity(0.9), .clear]),
                                           center: p, startRadius: w * 0.2, endRadius: w * 0.85))
        }
        // shadow
        ctx.fill(Path(roundedRect: r.offsetBy(dx: 2, dy: 5), cornerRadius: 10), with: .color(.black.opacity(0.28 * alpha)))
        let face = Path(roundedRect: r, cornerRadius: 10)
        let wrong = t.state == .wrong
        ctx.fill(face, with: .linearGradient(Gradient(colors: wrong ? [Color(hex: 0xf0a08c), Color(hex: 0xd8624a)]
                                                                     : [Color(hex: 0xfdf6e3), Color(hex: 0xead7a8)]),
                                             startPoint: CGPoint(x: r.midX, y: r.minY), endPoint: CGPoint(x: r.midX, y: r.maxY)))
        // vellum edge: a red rule line and gilt corners, like a page margin
        ctx.stroke(Path(roundedRect: r.insetBy(dx: 4, dy: 4), cornerRadius: 7), with: .color(Color(hex: 0xb2442e).opacity(0.35)), lineWidth: 1)
        ctx.stroke(face, with: .color(Color(hex: wrong ? 0x8a2a1a : (lit ? Lu.gold : 0x9c7b33))), lineWidth: lit ? 3.5 : 2.5)
        for (cx, cy) in [(r.minX + 7, r.minY + 7), (r.maxX - 7, r.minY + 7), (r.minX + 7, r.maxY - 7), (r.maxX - 7, r.maxY - 7)] {
            ctx.fill(Path(ellipseIn: CGRect(x: cx - 2.5, y: cy - 2.5, width: 5, height: 5)), with: .color(Color(hex: 0xc99a2e)))
        }
        ctx.draw(Text(t.text).font(.system(size: tileFont * k, weight: .bold, design: .serif))
                    .foregroundColor(Color(hex: wrong ? 0x4a1208 : 0x2a1608)),
                 at: CGPoint(x: p.x, y: p.y - 1))
        // Right / wrong as a ✓ / ✗ badge, not by colour alone (the shown answer after a miss gets ✓).
        if wrong || lit {
            let c = CGPoint(x: r.maxX - 6, y: r.minY + 4)
            let disc = CGRect(x: c.x - 13, y: c.y - 13, width: 26, height: 26)
            ctx.fill(Path(ellipseIn: disc), with: .color(.white))
            ctx.fill(Path(ellipseIn: disc.insetBy(dx: 2.5, dy: 2.5)),
                     with: .color(Color(hex: (wrong ? AnswerVerdict.wrong : .right).fill)))
            ctx.draw(Text(wrong ? "✗" : "✓").font(luFont(16)).foregroundColor(.white), at: c)
        }
        ctx.opacity = 1
    }
}

// MARK: - Views

private struct SCBoxKey: PreferenceKey {
    static let defaultValue: [Int: CGRect] = [:]
    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) { value.merge(nextValue()) { $1 } }
}
private struct SCPanelKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

struct ScriptoriumView: View {
    let onClose: () -> Void
    @StateObject private var model = ScriptModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.scrollCatcher.spec ?? GameSpec(title: "Scriptorium", mechanic: "", premise: "", game: .scrollCatcher),
                    accent: Lu.mint, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { ScriptoriumHall(model: model) }) {
            ZStack(alignment: .top) {
                GameClock(model.phase) { now in
                    Canvas { ctx, size in
                        model.step(now, size: size)
                        model.render(&ctx)
                    }
                    // VoiceOver: the falling tiles are drawn, so offer each as a "catch" action.
                    .accessibilityElement()
                    .accessibilityLabel(model.liveTileTexts.isEmpty ? "Letter tiles" : "Falling tiles: " + model.liveTileTexts.joined(separator: ", "))
                    .accessibilityHint("Swipe up or down for the actions to catch a tile")
                    .accessibilityActions {
                        ForEach(model.liveTileTexts, id: \.self) { t in
                            Button("Catch \(t)") { model.catchTile(t) }
                        }
                    }
                }
                .contentShape(Rectangle())
                .gesture(SpatialTapGesture().onEnded { model.tap(at: $0.location) })

                VStack(spacing: 0) {
                    HUDSpace(54)
                    ScriptPage(model: model)
                        .padding(.horizontal, 12)
                        .background(GeometryReader { g in
                            Color.clear.preference(key: SCPanelKey.self, value: g.frame(in: .named("scrip")).maxY)
                        })
                    Spacer(minLength: 0)
                }

                if let l = model.lesson {
                    VStack { Spacer(); LessonCard(lesson: l); Spacer(); Spacer() }
                        .padding(.top, model.panelBottom)
                        .padding(.horizontal, 22)
                        .transition(.scale(scale: 0.85).combined(with: .opacity))
                        .allowsHitTesting(false)
                }
            }
            .coordinateSpace(name: "scrip")
            .onPreferenceChange(SCBoxKey.self) { model.boxFrames = $0 }
            .onPreferenceChange(SCPanelKey.self) { model.panelBottom = $0 }
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

/// The manuscript page: the picture (tap to hear), the word being written behind its illuminated
/// initial, the sound boxes, and the sentence when there is one.
private struct ScriptPage: View {
    @ObservedObject var model: ScriptModel

    var body: some View {
        let wd = model.word
        VStack(spacing: 9) {
            HStack(spacing: 10) {
                Button { model.sayWord() } label: { picture(wd) }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Hear the word")
                WrittenWord(model: model)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            SoundBoxes(model: model)
            if let s = wd.sentence {
                Text(blanked(s, wd.text))
                    .font(.system(size: 17, weight: .semibold, design: .serif)).italic()
                    .foregroundStyle(Color(hex: 0x4a2a12))
                    .multilineTextAlignment(.center)
                    .lineLimit(2).minimumScaleFactor(0.7)
                    .onTapGesture { model.sayWord() }
                    .accessibilityAddTraits(.isButton)
                    .accessibilityHint("Double-tap to hear the word")
            }
        }
        .padding(.horizontal, 14).padding(.top, 12).padding(.bottom, 12)
        .background(PageBackground())
        .id(model.wordID)
        .transition(.opacity)
    }

    private func blanked(_ s: String, _ word: String) -> String {
        guard let r = s.range(of: word, options: .caseInsensitive) else { return s }
        return s.replacingCharacters(in: r, with: "______")
    }

    @ViewBuilder private func picture(_ wd: SCWord) -> some View {
        ZStack(alignment: .bottomTrailing) {
            Circle().fill(RadialGradient(colors: [Color(hex: 0xfff7e2), Color(hex: 0xe9d3a0)], center: .center, startRadius: 4, endRadius: 40))
                .overlay(Circle().stroke(Color(hex: 0xb8862e), lineWidth: 3))
                .overlay(Circle().stroke(Color(hex: 0x7a2e1c).opacity(0.5), lineWidth: 1).padding(5))
            if wd.emoji.isEmpty {
                Image(systemName: "text.bubble.fill").font(.system(size: 30)).foregroundStyle(Color(hex: 0x7a4a20))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                Text(wd.emoji).font(.system(size: 42)).frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            Image(systemName: "speaker.wave.2.fill")
                .font(.system(size: 12, weight: .bold)).foregroundStyle(Color(hex: Lu.inkDark))
                .frame(width: 24, height: 24).background(Circle().fill(Color(hex: Lu.gold)))
                .overlay(Circle().stroke(Color(hex: Lu.goldLine), lineWidth: 1.5))
                .offset(x: 3, y: 3)
        }
        .frame(width: 72, height: 72)
    }
}

/// Parchment on the slanted desk: cream vellum, ruled margins, a red-and-blue border.
private struct PageBackground: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 6)
                .fill(LinearGradient(colors: [Color(hex: 0xfaf0d6), Color(hex: 0xecd9ab)], startPoint: .top, endPoint: .bottom))
            RoundedRectangle(cornerRadius: 4).stroke(Color(hex: 0x9a3524).opacity(0.55), lineWidth: 1.2).padding(5)
            RoundedRectangle(cornerRadius: 3).stroke(Color(hex: 0x2b4c8c).opacity(0.45), lineWidth: 1).padding(8)
            // foxing and age at the corners
            RadialGradient(colors: [.clear, Color(hex: 0xb08a4a).opacity(0.28)], center: .center, startRadius: 90, endRadius: 260)
                .clipShape(RoundedRectangle(cornerRadius: 6))
        }
        .shadow(color: .black.opacity(0.45), radius: 10, y: 6)
    }
}

/// The word as the scribe writes it: an illuminated initial that gilds as the sounds fill in, then
/// the rest in ink, with faint rules where letters are still to come.
private struct WrittenWord: View {
    @ObservedObject var model: ScriptModel

    var body: some View {
        let wd = model.word
        let letters = Array(wd.text)
        let n = model.segsCount
        let progress = CGFloat(model.filled) / CGFloat(max(1, n))
        let rest = max(1, letters.count - 1)
        GeometryReader { g in
            let slot = min(30, (g.size.width - 70) / CGFloat(rest))
            HStack(alignment: .bottom, spacing: 4) {
                Initial(letter: model.written(0) ? String(letters[0]).uppercased() : nil, progress: progress, done: model.done)
                    .frame(width: 62, height: 62)
                HStack(alignment: .bottom, spacing: 0) {
                    ForEach(Array(1..<max(2, letters.count)), id: \.self) { j in
                        ZStack(alignment: .bottom) {
                            Rectangle().fill(Color(hex: 0x8a5a2b).opacity(0.35)).frame(height: 1.5).padding(.horizontal, 2)
                            if j < letters.count && model.written(j) {
                                Text(String(letters[j]))
                                    .font(.system(size: slot * 1.25, weight: .semibold, design: .serif))
                                    .foregroundStyle(Color(hex: 0x2a1608))
                                    .transition(.scale(scale: 0.3, anchor: .bottom).combined(with: .opacity))
                                    .padding(.bottom, 2)
                            }
                        }
                        // bottom: a slot with no letter yet is only its 1.5-pt rule, which the frame
                        // centred — the rules floated at mid-height and dropped to the line as letters came.
                        .frame(width: slot, height: slot * 1.55, alignment: .bottom)
                    }
                }
            }
            .frame(maxHeight: .infinity)
        }
        .frame(height: 66)
    }
}

extension ScriptModel {
    var segsCount: Int { word.segs.count }
    /// Letter `j` of the word is on the page.
    func written(_ j: Int) -> Bool { j < owner.count && owner[j] < filled }
}

/// The illuminated initial: a lapis square with a red frame. Its letter appears in ink when the first
/// sound is written; gold leaf rises through it with every sound after; finished, it shines.
private struct Initial: View {
    let letter: String?
    let progress: CGFloat
    let done: Bool
    @State private var sweep = false

    var body: some View {
        GeometryReader { g in
            let s = g.size.width
            ZStack {
                RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x8a2a1c))
                RoundedRectangle(cornerRadius: 3).fill(LinearGradient(colors: [Color(hex: 0x2f56a0), Color(hex: 0x1d3770)], startPoint: .top, endPoint: .bottom))
                    .padding(4)
                // vine flourish
                Path { p in
                    p.move(to: CGPoint(x: s * 0.16, y: s * 0.84))
                    p.addCurve(to: CGPoint(x: s * 0.84, y: s * 0.16), control1: CGPoint(x: s * 0.1, y: s * 0.3), control2: CGPoint(x: s * 0.6, y: s * 0.1))
                }
                .stroke(Color(hex: 0x6fa36a).opacity(0.75), style: StrokeStyle(lineWidth: 1.6, lineCap: .round))
                ForEach(0..<4, id: \.self) { k in
                    Circle().fill(Color(hex: k % 2 == 0 ? 0xe8c25a : 0xf3ead2))
                        .frame(width: 5, height: 5)
                        .position(x: k % 2 == 0 ? 8 : s - 8, y: k < 2 ? 8 : s - 8)
                }
                if let l = letter {
                    let font = Font.system(size: s * 0.66, weight: .black, design: .serif)
                    ZStack {
                        Text(l).font(font).foregroundStyle(Color(hex: 0xf3ead2))
                        Text(l).font(font)
                            .foregroundStyle(LinearGradient(colors: [Color(hex: 0xfff1a8), Color(hex: 0xe2a92a), Color(hex: 0xa8741a)], startPoint: .top, endPoint: .bottom))
                            .mask(VStack(spacing: 0) { Spacer(minLength: 0); Rectangle().frame(height: s * progress) })
                    }
                    .shadow(color: .black.opacity(0.5), radius: 1, y: 1)
                    .transition(.scale(scale: 0.4).combined(with: .opacity))
                } else {
                    Text("❦").font(.system(size: s * 0.42)).foregroundStyle(Color(hex: 0xe8c25a).opacity(0.65))
                }
                if done {
                    LinearGradient(colors: [.clear, .white.opacity(0.75), .clear], startPoint: .leading, endPoint: .trailing)
                        .frame(width: s * 0.4)
                        .rotationEffect(.degrees(20))
                        .offset(x: sweep ? s : -s)
                        .blendMode(.plusLighter)
                        .onAppear { withAnimation(.easeInOut(duration: 0.8)) { sweep = true } }
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 4))
            .overlay(RoundedRectangle(cornerRadius: 4).stroke(Color(hex: done ? Lu.gold : 0xc9952e), lineWidth: done ? 3 : 2))
            .shadow(color: Color(hex: Lu.gold).opacity(done ? 0.8 : 0), radius: 10)
            .animation(.easeOut(duration: 0.35), value: progress)
            .animation(.spring(response: 0.35, dampingFraction: 0.6), value: letter)
        }
    }
}

/// One box per sound. Filled boxes show the spelling in ink under the sound; the box now falling
/// pulses. Tap any box to hear its sound.
private struct SoundBoxes: View {
    @ObservedObject var model: ScriptModel
    @State private var pulse = false

    var body: some View {
        let segs = model.word.segs
        let n = segs.count
        GeometryReader { g in
            let bw = min(64, (g.size.width - CGFloat(n - 1) * 5) / CGFloat(n))
            HStack(spacing: 5) {
                ForEach(segs.indices, id: \.self) { i in
                    box(i, segs[i], w: bw)
                        .background(GeometryReader { b in
                            Color.clear.preference(key: SCBoxKey.self, value: [i: b.frame(in: .named("scrip"))])
                        })
                        .onTapGesture { model.saySound(i) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(i < model.filled ? "Sound \(i + 1), spelled \(segs[i].spell)" : "Sound \(i + 1)")
                        .accessibilityHint("Double-tap to hear it")
                        .accessibilityAddTraits(.isButton)
                }
            }
            .frame(maxWidth: .infinity)
        }
        .frame(height: 54)
        .onAppear { withAnimation(.easeInOut(duration: 0.7).repeatForever()) { pulse = true } }
    }

    @ViewBuilder private func box(_ i: Int, _ s: SCSeg, w: CGFloat) -> some View {
        let isFilled = i < model.filled
        let isNow = i == model.filled && !model.done && model.waves[i] != nil
        // The /label/ shows unless this sound's wave offers other SOUNDS (then the label would tell).
        let showLabel = isFilled || (model.waves[i]?.pure ?? true)
        let label = scSounds[s.sound]?.label ?? s.sound
        VStack(spacing: 1) {
            if showLabel {
                Text(label).font(.system(size: min(15, w * 0.3), weight: .bold, design: .rounded))
                    .foregroundStyle(Color(hex: isFilled ? 0x7a4a20 : 0x5a3412))
                    .lineLimit(1).minimumScaleFactor(0.7).allowsTightening(true)
            } else {
                Image(systemName: "ear").font(.system(size: min(16, w * 0.32), weight: .bold))
                    .foregroundStyle(Color(hex: 0x5a3412))
            }
            Text(isFilled ? s.spell : " ")
                .font(.system(size: min(19, w * 0.42), weight: .bold, design: .serif))
                .foregroundStyle(Color(hex: 0x2a1608))
                .lineLimit(1).minimumScaleFactor(0.7).allowsTightening(true)
        }
        .padding(.horizontal, 2)
        .frame(width: w, height: 50)
        .background(RoundedRectangle(cornerRadius: 7).fill(Color(hex: isFilled ? (model.done ? 0xd9e7b8 : 0xf1d98c) : 0xefe2bf)))
        .overlay(RoundedRectangle(cornerRadius: 7)
            .stroke(Color(hex: isNow ? 0xb2442e : 0xa88a5a), lineWidth: isNow ? 3 : 1.5)
            .opacity(isNow ? (pulse ? 1 : 0.4) : 1))
        .overlay(alignment: .topTrailing) {
            if isNow && model.hush {
                Image(systemName: "speaker.wave.1.fill").font(.system(size: 11, weight: .bold))
                    .foregroundStyle(Color(hex: 0xb2442e)).padding(3)
            }
        }
        .scaleEffect(isNow ? 1.06 : 1)
    }
}

/// The miss card: the right spelling, the word with it marked, and the rule.
private struct LessonCard: View {
    let lesson: SCLesson
    var body: some View {
        VStack(spacing: 8) {
            HStack(spacing: 12) {
                Text(lesson.spell)
                    .font(.system(size: 30, weight: .bold, design: .serif))
                    .foregroundStyle(Color(hex: 0x2a1608))
                    .padding(.horizontal, 14).padding(.vertical, 4)
                    .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: Lu.gold)))
                libMarked(lesson.marked, base: 0x2a1608, mark: 0xb2442e)
                    .font(.system(size: 34, weight: .bold, design: .serif))
            }
            Text(lesson.rule)
                .font(.system(size: 16, weight: .semibold, design: .serif))
                .foregroundStyle(Color(hex: 0x4a2a12))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
        .frame(maxWidth: 380)
        .background(Parchment(radius: 14))
    }
}

// MARK: - The scriptorium

/// Stone walls, a tall arched window at dusk with its shaft of light, armaria of scrolls on both
/// sides, and the monk's desk across the front: candle, open codex, inkwell and quill, and the rack
/// where this run's finished scrolls pile up.
private struct ScriptoriumHall: View {
    @ObservedObject var model: ScriptModel

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let deskTop = h * 0.86
            ZStack(alignment: .topLeading) {
                Canvas { ctx, size in ScriptoriumHall.drawRoom(&ctx, size, deskTop: deskTop) }
                TimelineView(.animation(minimumInterval: 1 / 24, paused: model.phase != .playing)) { tl in
                    Canvas { ctx, size in
                        ScriptoriumHall.drawLiving(&ctx, size, deskTop: deskTop, t: tl.date.timeIntervalSinceReferenceDate)
                    }
                }
                ScrollRack(count: model.scrolls)
                    .frame(width: min(150, w * 0.32), height: 58)
                    .position(x: w - min(150, w * 0.32) / 2 - 12, y: deskTop - 47)
            }
            .frame(width: w, height: h)
        }
    }

    static func windowRect(_ size: CGSize, deskTop: CGFloat) -> CGRect {
        let ww = min(170, size.width * 0.38)
        let top = size.height * 0.36, bottom = deskTop - size.height * 0.1
        return CGRect(x: size.width / 2 - ww / 2, y: top, width: ww, height: max(120, bottom - top))
    }

    static func arch(_ r: CGRect) -> Path {
        Path { p in
            let rad = r.width / 2
            p.move(to: CGPoint(x: r.minX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.minY + rad))
            p.addArc(center: CGPoint(x: r.midX, y: r.minY + rad), radius: rad, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.closeSubpath()
        }
    }

    static func drawRoom(_ ctx: inout GraphicsContext, _ size: CGSize, deskTop: CGFloat) {
        let w = size.width, h = size.height
        // Wall: warm limestone in courses.
        ctx.fill(Path(CGRect(origin: .zero, size: size)),
                 with: .linearGradient(Gradient(colors: [Color(hex: 0x2e1d10), Color(hex: 0x5e432a), Color(hex: 0x6c4e31)]),
                                       startPoint: .zero, endPoint: CGPoint(x: 0, y: deskTop)))
        let rowH: CGFloat = 30, bw: CGFloat = 62
        var row = 0
        var y: CGFloat = 0
        while y < deskTop {
            var x: CGFloat = row % 2 == 0 ? 0 : -bw / 2
            var col = 0
            while x < w {
                let v = libHash(row * 31 + col, 7)
                let r = CGRect(x: x + 1.5, y: y + 1.5, width: bw - 3, height: rowH - 3)
                let lift = 0.05 + 0.1 * Double(y / deskTop)
                ctx.fill(Path(roundedRect: r, cornerRadius: 3), with: .color(Color(hex: v > 0.5 ? 0xc9a676 : 0xb8935f).opacity(lift + Double(v) * 0.06)))
                x += bw; col += 1
            }
            y += rowH; row += 1
        }

        // The window: dusk over the hills, leaded panes, a stone surround and sill.
        let win = windowRect(size, deskTop: deskTop)
        let surround = win.insetBy(dx: -13, dy: -13)
        ctx.fill(arch(surround), with: .linearGradient(Gradient(colors: [Color(hex: 0xd8b98a), Color(hex: 0xa88456)]),
                                                       startPoint: CGPoint(x: surround.minX, y: 0), endPoint: CGPoint(x: surround.maxX, y: 0)))
        ctx.stroke(arch(surround), with: .color(Color(hex: 0x5a3d22).opacity(0.6)), lineWidth: 2)
        ctx.drawLayer { l in
            l.clip(to: arch(win))
            l.fill(Path(win), with: .linearGradient(Gradient(colors: [Color(hex: 0x1d2a5c), Color(hex: 0x4d5f9e), Color(hex: 0xe9a868), Color(hex: 0xf6d08c)]),
                                                     startPoint: CGPoint(x: 0, y: win.minY), endPoint: CGPoint(x: 0, y: win.maxY)))
            // evening star + crescent moon
            l.fill(Path(ellipseIn: CGRect(x: win.minX + win.width * 0.66, y: win.minY + win.width * 0.32, width: 16, height: 16)), with: .color(Color(hex: 0xfff4d0)))
            l.fill(Path(ellipseIn: CGRect(x: win.minX + win.width * 0.66 + 5, y: win.minY + win.width * 0.32 - 3, width: 15, height: 15)), with: .color(Color(hex: 0x24336a)))
            l.fill(Path(ellipseIn: CGRect(x: win.minX + win.width * 0.25, y: win.minY + win.width * 0.45, width: 3, height: 3)), with: .color(.white.opacity(0.8)))
            // hills and cypresses
            var hills = Path()
            hills.move(to: CGPoint(x: win.minX, y: win.maxY - win.height * 0.2))
            hills.addCurve(to: CGPoint(x: win.maxX, y: win.maxY - win.height * 0.26),
                           control1: CGPoint(x: win.minX + win.width * 0.35, y: win.maxY - win.height * 0.36),
                           control2: CGPoint(x: win.minX + win.width * 0.6, y: win.maxY - win.height * 0.1))
            hills.addLine(to: CGPoint(x: win.maxX, y: win.maxY)); hills.addLine(to: CGPoint(x: win.minX, y: win.maxY)); hills.closeSubpath()
            l.fill(hills, with: .color(Color(hex: 0x4a4a3a)))
            var near = Path()
            near.move(to: CGPoint(x: win.minX, y: win.maxY - win.height * 0.08))
            near.addQuadCurve(to: CGPoint(x: win.maxX, y: win.maxY - win.height * 0.12), control: CGPoint(x: win.midX, y: win.maxY - win.height * 0.2))
            near.addLine(to: CGPoint(x: win.maxX, y: win.maxY)); near.addLine(to: CGPoint(x: win.minX, y: win.maxY)); near.closeSubpath()
            l.fill(near, with: .color(Color(hex: 0x2c3524)))
            for (fx, hh) in [(0.24, 0.3), (0.31, 0.22), (0.78, 0.27)] as [(CGFloat, CGFloat)] {
                let cx = win.minX + win.width * fx, base = win.maxY - win.height * 0.12
                l.fill(Path(ellipseIn: CGRect(x: cx - 6, y: base - win.height * hh, width: 12, height: win.height * hh + 4)), with: .color(Color(hex: 0x1c2618)))
            }
            // leaded diamond panes
            var lead = Path()
            let step: CGFloat = 22
            var k = -win.height
            while k < win.width + win.height {
                lead.move(to: CGPoint(x: win.minX + k, y: win.minY)); lead.addLine(to: CGPoint(x: win.minX + k - win.height, y: win.maxY))
                lead.move(to: CGPoint(x: win.minX + k, y: win.minY)); lead.addLine(to: CGPoint(x: win.minX + k + win.height, y: win.maxY))
                k += step
            }
            l.stroke(lead, with: .color(Color(hex: 0x241608).opacity(0.55)), lineWidth: 1.2)
            l.fill(Path(CGRect(x: win.midX - 2.5, y: win.minY, width: 5, height: win.height)), with: .color(Color(hex: 0x3a2614)))
            l.fill(Path(CGRect(x: win.minX, y: win.minY + win.height * 0.55, width: win.width, height: 4)), with: .color(Color(hex: 0x3a2614)))
        }
        ctx.fill(Path(roundedRect: CGRect(x: surround.minX - 8, y: win.maxY, width: surround.width + 16, height: 12), cornerRadius: 2),
                 with: .color(Color(hex: 0xc4a274)))
        // A pot of quills and a little potted herb on the sill.
        ctx.draw(Text("🪴").font(.system(size: 22)), at: CGPoint(x: win.minX + 12, y: win.maxY - 9))

        // The light shaft from the window down to the desk.
        var shaft = Path()
        shaft.move(to: CGPoint(x: win.minX + 6, y: win.midY))
        shaft.addLine(to: CGPoint(x: win.maxX - 6, y: win.minY + win.width * 0.4))
        shaft.addLine(to: CGPoint(x: w * 0.86, y: deskTop))
        shaft.addLine(to: CGPoint(x: w * 0.22, y: deskTop))
        shaft.closeSubpath()
        ctx.fill(shaft, with: .linearGradient(Gradient(colors: [Color(hex: 0xffd894).opacity(0.22), Color(hex: 0xffd894).opacity(0.03)]),
                                              startPoint: CGPoint(x: 0, y: win.minY), endPoint: CGPoint(x: 0, y: deskTop)))

        // Armaria — tall scroll cupboards at both sides.
        let caseW = min(78, w * 0.18), caseTop = h * 0.3
        for side in 0..<2 {
            let x0 = side == 0 ? -6 : w - caseW + 6
            let frame = CGRect(x: x0, y: caseTop, width: caseW, height: deskTop - caseTop)
            ctx.fill(Path(frame), with: .linearGradient(Gradient(colors: [Color(hex: 0x5a3518), Color(hex: 0x3a2210)]),
                                                        startPoint: CGPoint(x: frame.minX, y: 0), endPoint: CGPoint(x: frame.maxX, y: 0)))
            ctx.fill(Path(CGRect(x: frame.minX - 4, y: caseTop - 10, width: caseW + 8, height: 12)), with: .color(Color(hex: 0x6e4422)))
            let rows = max(3, Int((frame.height - 10) / 52))
            let cellH = (frame.height - 10) / CGFloat(rows)
            for r in 0..<rows {
                // one pigeonhole per shelf, its scrolls piled end-on in a little pyramid
                let cell = CGRect(x: frame.minX + 7, y: frame.minY + 6 + CGFloat(r) * cellH, width: caseW - 14, height: cellH - 6)
                ctx.fill(Path(roundedRect: cell, cornerRadius: 2), with: .color(Color(hex: 0x1e1108)))
                let d: CGFloat = min(15, (cell.width - 6) / 4)
                let base = 2 + Int(libHash(side * 50 + r * 7, 3) * 2.99)
                for row in 0..<base {
                    let k = base - row
                    for e in 0..<k {
                        let cx = cell.midX + (CGFloat(e) - CGFloat(k - 1) / 2) * (d + 1)
                        let cy = cell.maxY - d / 2 - 2 - CGFloat(row) * (d - 1.5)
                        guard cy - d / 2 > cell.minY + 2 else { continue }
                        let rr = CGRect(x: cx - d / 2, y: cy - d / 2, width: d, height: d)
                        ctx.fill(Path(ellipseIn: rr), with: .color(Color(hex: [0xe8d4a6, 0xd9c08a, 0xf0e2c0][(r + e + row) % 3]).opacity(0.85)))
                        ctx.stroke(Path(ellipseIn: rr.insetBy(dx: d * 0.18, dy: d * 0.18)), with: .color(Color(hex: 0xa88456).opacity(0.7)), lineWidth: 0.8)
                        ctx.fill(Path(ellipseIn: rr.insetBy(dx: d * 0.4, dy: d * 0.4)), with: .color(Color(hex: 0x7a4a22)))
                    }
                }
                if libHash(side * 9 + r * 3, 11) > 0.5 {
                    ctx.fill(Path(CGRect(x: cell.maxX - 9, y: cell.minY + 3, width: 5, height: 12)), with: .color(Color(hex: 0xb2442e)))
                }
            }
        }

        // The desk across the front: a slanted writing top over a carved walnut front.
        let top = CGRect(x: -10, y: deskTop - 18, width: w + 20, height: 22)
        var slope = Path()
        slope.move(to: CGPoint(x: -10, y: deskTop + 4)); slope.addLine(to: CGPoint(x: 6, y: deskTop - 18))
        slope.addLine(to: CGPoint(x: w - 6, y: deskTop - 18)); slope.addLine(to: CGPoint(x: w + 10, y: deskTop + 4)); slope.closeSubpath()
        ctx.fill(slope, with: .linearGradient(Gradient(colors: [Color(hex: 0x8e5c33), Color(hex: 0x6b4024)]),
                                              startPoint: CGPoint(x: 0, y: top.minY), endPoint: CGPoint(x: 0, y: top.maxY)))
        ctx.fill(Path(CGRect(x: -10, y: deskTop + 4, width: w + 20, height: 7)), with: .color(Color(hex: 0xb07a45)))
        ctx.fill(Path(CGRect(x: -10, y: deskTop + 11, width: w + 20, height: h - deskTop)),
                 with: .linearGradient(Gradient(colors: [Color(hex: 0x5a341a), Color(hex: 0x2e1a0c)]),
                                       startPoint: CGPoint(x: 0, y: deskTop + 11), endPoint: CGPoint(x: 0, y: h)))
        // carved arcade on the desk front
        let arches = max(4, Int(w / 70))
        for k in 0..<arches {
            let aw = w / CGFloat(arches)
            let r = CGRect(x: CGFloat(k) * aw + 10, y: deskTop + 24, width: aw - 20, height: min(60, h - deskTop - 34))
            ctx.stroke(arch(r), with: .color(Color(hex: 0x1e1006).opacity(0.6)), lineWidth: 3)
            ctx.stroke(arch(r.offsetBy(dx: 1, dy: 1)), with: .color(Color(hex: 0x8a5a33).opacity(0.35)), lineWidth: 1)
        }

        // The open codex in the middle of the desk.
        let bx = w * 0.42, by = deskTop - 12
        for side in [-1.0, 1.0] as [CGFloat] {
            var page = Path()
            page.move(to: CGPoint(x: bx, y: by + 4))
            page.addQuadCurve(to: CGPoint(x: bx + side * 58, y: by + 2), control: CGPoint(x: bx + side * 28, y: by - 6))
            page.addLine(to: CGPoint(x: bx + side * 52, y: by - 30))
            page.addQuadCurve(to: CGPoint(x: bx, y: by - 26), control: CGPoint(x: bx + side * 26, y: by - 36))
            page.closeSubpath()
            ctx.fill(page, with: .color(Color(hex: side < 0 ? 0xf1e3bf : 0xe8d6aa)))
            ctx.stroke(page, with: .color(Color(hex: 0x8a6a3a).opacity(0.6)), lineWidth: 1)
            for ln in 0..<4 {
                let yy = by - 22 + CGFloat(ln) * 6
                ctx.stroke(Path { p in p.move(to: CGPoint(x: bx + side * 10, y: yy)); p.addLine(to: CGPoint(x: bx + side * 44, y: yy - 1)) },
                           with: .color(Color(hex: 0x5a3a1a).opacity(0.35)), lineWidth: 1.2)
            }
        }
        ctx.fill(Path(CGRect(x: bx - 46, y: by - 25, width: 9, height: 10)), with: .color(Color(hex: 0x2f56a0)))
        ctx.stroke(Path { p in p.move(to: CGPoint(x: bx, y: by - 26)); p.addLine(to: CGPoint(x: bx, y: by + 4)) }, with: .color(Color(hex: 0x6a4a22)), lineWidth: 1.5)

        // Inkwell and quill.
        let ix = w * 0.56, iy = deskTop - 14
        ctx.fill(Path(ellipseIn: CGRect(x: ix - 14, y: iy - 4, width: 28, height: 10)), with: .color(.black.opacity(0.3)))
        ctx.fill(Path(roundedRect: CGRect(x: ix - 12, y: iy - 20, width: 24, height: 20), cornerRadius: 8), with: .color(Color(hex: 0x1b1f2e)))
        ctx.fill(Path(roundedRect: CGRect(x: ix - 7, y: iy - 25, width: 14, height: 7), cornerRadius: 2), with: .color(Color(hex: 0x2a3044)))
        ctx.fill(Path(ellipseIn: CGRect(x: ix - 8, y: iy - 17, width: 5, height: 8)), with: .color(.white.opacity(0.25)))
        var shaftQ = Path()
        shaftQ.move(to: CGPoint(x: ix - 1, y: iy - 22))
        shaftQ.addQuadCurve(to: CGPoint(x: ix + 30, y: iy - 84), control: CGPoint(x: ix + 4, y: iy - 60))
        ctx.stroke(shaftQ, with: .color(Color(hex: 0xd8c8a8)), lineWidth: 1.6)
        var vane = Path()
        vane.move(to: CGPoint(x: ix + 3, y: iy - 40))
        vane.addQuadCurve(to: CGPoint(x: ix + 34, y: iy - 92), control: CGPoint(x: ix - 6, y: iy - 82))
        vane.addQuadCurve(to: CGPoint(x: ix + 8, y: iy - 36), control: CGPoint(x: ix + 30, y: iy - 56))
        vane.closeSubpath()
        ctx.fill(vane, with: .linearGradient(Gradient(colors: [Color(hex: 0xfaf6ec), Color(hex: 0xcfc4ae)]),
                                             startPoint: CGPoint(x: ix, y: iy - 90), endPoint: CGPoint(x: ix + 20, y: iy - 40)))

        // Candle holder (the flame is alive — see drawLiving).
        let cx = w * 0.13, cy = deskTop - 12
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 20, y: cy - 4, width: 40, height: 11)), with: .color(Color(hex: 0xa8782a)))
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 16, y: cy - 6, width: 32, height: 8)), with: .color(Color(hex: 0xe0b04a)))
        ctx.fill(Path(roundedRect: CGRect(x: cx - 7, y: cy - 50, width: 14, height: 46), cornerRadius: 3),
                 with: .linearGradient(Gradient(colors: [Color(hex: 0xf8efd8), Color(hex: 0xd9c9a2)]),
                                       startPoint: CGPoint(x: cx - 7, y: 0), endPoint: CGPoint(x: cx + 7, y: 0)))
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 3, y: cy - 46, width: 5, height: 14)), with: .color(Color(hex: 0xf8efd8)))

        // Vignette so the page and tiles pop.
        ctx.fill(Path(CGRect(origin: .zero, size: size)),
                 with: .radialGradient(Gradient(colors: [.clear, .black.opacity(0.45)]), center: CGPoint(x: w / 2, y: h * 0.55),
                                       startRadius: min(w, h) * 0.35, endRadius: max(w, h) * 0.75))
    }

    /// The living bits: the candle flame and its glow, and dust motes drifting in the window light.
    static func drawLiving(_ ctx: inout GraphicsContext, _ size: CGSize, deskTop: CGFloat, t: Double) {
        let w = size.width
        let cx = w * 0.13, fy = deskTop - 12 - 50
        let flick = CGFloat(sin(t * 9) * 0.5 + sin(t * 13.7) * 0.3)
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 90, y: fy - 90, width: 180, height: 180)),
                 with: .radialGradient(Gradient(colors: [Color(hex: 0xffc46b).opacity(0.32 + Double(flick) * 0.04), .clear]),
                                       center: CGPoint(x: cx, y: fy), startRadius: 4, endRadius: 90))
        var flame = Path()
        let fh: CGFloat = 20 + flick * 3
        flame.move(to: CGPoint(x: cx, y: fy - fh))
        flame.addQuadCurve(to: CGPoint(x: cx, y: fy + 2), control: CGPoint(x: cx + 9 + flick * 2, y: fy - 4))
        flame.addQuadCurve(to: CGPoint(x: cx, y: fy - fh), control: CGPoint(x: cx - 9 + flick * 2, y: fy - 4))
        ctx.fill(flame, with: .linearGradient(Gradient(colors: [Color(hex: 0xfff3c0), Color(hex: 0xffa53a)]),
                                              startPoint: CGPoint(x: cx, y: fy - fh), endPoint: CGPoint(x: cx, y: fy)))
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 2.5, y: fy - 7, width: 5, height: 8)), with: .color(Color(hex: 0x6a8ad8).opacity(0.7)))
        // dust motes in the light shaft
        let win = windowRect(size, deskTop: deskTop)
        for i in 0..<14 {
            let a = Double(libHash(i, 5)), b = Double(libHash(i, 9))
            let period = 14 + a * 10
            let ph = (t / period + b).truncatingRemainder(dividingBy: 1)
            let y = win.midY + CGFloat(ph) * (deskTop - win.midY)
            let span = (w * 0.86 - w * 0.22) * CGFloat(ph) + win.width * CGFloat(1 - ph)
            let x0 = win.minX + (w * 0.22 - win.minX) * CGFloat(ph)
            let x = x0 + span * CGFloat(a) + CGFloat(sin(t * 0.7 + Double(i)) * 6)
            ctx.opacity = 0.5 * sin(ph * .pi)
            ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 2.6, height: 2.6)), with: .color(Color(hex: 0xfff0c8)))
        }
        ctx.opacity = 1
    }
}

/// The rack on the desk: each finished word is rolled up and laid on the pile (up to 10 shown).
private struct ScrollRack: View {
    let count: Int
    var body: some View {
        GeometryReader { g in
            let sw = g.size.width / 4.3, sh: CGFloat = 16
            ZStack(alignment: .bottom) {
                // the cradle
                RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0x4a2a12)).frame(height: 7)
                ForEach(0..<min(count, 10), id: \.self) { k in
                    let (row, col) = Self.slot(k)
                    let perRow = 4 - row
                    let x = (CGFloat(col) - CGFloat(perRow - 1) / 2) * (sw + 2)
                    ScrollRoll(tint: [0xf3e5c0, 0xead39c, 0xf6ebd2][k % 3], ribbon: [0xb2442e, 0x2f56a0, 0x5a8a3a][k % 3])
                        .frame(width: sw, height: sh)
                        .offset(x: x, y: -7 - CGFloat(row) * (sh - 1))
                        .transition(.scale(scale: 0.2).combined(with: .offset(y: -40)).combined(with: .opacity))
                }
                if count > 10 {
                    Text("×\(count)").font(luFont(13)).foregroundStyle(Color(hex: Lu.inkDark))
                        .padding(.horizontal, 6).padding(.vertical, 1)
                        .background(Capsule().fill(Color(hex: Lu.gold)))
                        .offset(x: g.size.width / 2 - 10, y: -74)
                }
            }
            .frame(width: g.size.width, height: g.size.height, alignment: .bottom)
        }
    }
    /// Pyramid slots: 4 on the bottom row, then 3, 2, 1.
    static func slot(_ k: Int) -> (Int, Int) {
        var k = k, row = 0
        while k >= 4 - row { k -= 4 - row; row += 1 }
        return (row, k)
    }
}

private struct ScrollRoll: View {
    let tint: UInt, ribbon: UInt
    var body: some View {
        ZStack {
            Capsule().fill(LinearGradient(colors: [Color(hex: tint), luShade(tint, -40)], startPoint: .top, endPoint: .bottom))
            Capsule().stroke(Color(hex: 0x7a5a2a).opacity(0.6), lineWidth: 1)
            Rectangle().fill(Color(hex: ribbon)).frame(width: 4)
            HStack { Circle().fill(Color(hex: 0x8a5a2b)).frame(width: 6, height: 6); Spacer(); Circle().fill(Color(hex: 0x8a5a2b)).frame(width: 6, height: 6) }
                .padding(.horizontal, 1)
        }
    }
}
