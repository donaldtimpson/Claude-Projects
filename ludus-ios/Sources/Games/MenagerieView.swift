import SwiftUI

// MARK: - The Escaped Menagerie  (Globe Trotters · drop it on the real map)
//
// The emperor's menagerie gates were left open and the animals are out. Each one waits in the
// keeper's wagon: drag it onto the big world map and drop it where it REALLY lives (wild and
// native — not zoos, not places people carried it to). Right: it trots home, its whole range
// glows and it stays on the map as a sticker. Wrong: it lands, the keeper says where that was
// ("That's Asia!"), then its true range lights up, the map flies there and it hops home — every
// miss shows the answer. The map is BIG (it fills the screen and pans sideways around the globe;
// regional rounds zoom in). Content: Resources/menagerie.json, checked by LUDUS_SELFCHECK.
//
// Continuous difficulty (tuned off `d`, never the level):
//   kinds fade in by tier — two big continents, spoken (1) → any continent (2.5) → habitats on a
//   biome-tinted map (4.5) → countries for famous natives, zoomed to a region (6.5) → the top: "who
//   lives here?" reverse rounds and look-alike traps (8). Old kinds stay as review;
//   animals: the famous ones first (fame 1 → 2 → 3 as d climbs);
//   continent tints fade out (d 2.5 → 5), so the shapes must be known; the biome hint word fades
//   out (d 6 → 7); trays grow 3 → 4 animals (d 8 → 10);
//   prompts are read aloud below d 6 (and hovering a continent names it below d 4);
//   a patience bar only from d 9.6 (well after the last new kind at 8): a generous 30 s → 14 s by
//   d 12. It starts after the voice / the camera move, and waits full until then.

enum EMKind { case pair, continent, biome, country, reverse, trap }

enum EMPlace: Equatable {
    case continent(String), country(String)
    var name: String { switch self { case .continent(let c), .country(let c): return c } }
}

struct EMRound {
    let kind: EMKind
    let animal: EMAnimal                // the answer
    var tray: [EMAnimal]
    var pair: [String] = []
    var place: EMPlace? = nil
    var twin: EMAnimal? = nil
    var camera: CGRect
    var fill: Bool
    var line: String
    var spoken: String
}

@MainActor
final class MenagerieModel: ArcadeModel {
    enum Stage { case waiting, landing, right, wrong }
    @Published var round: EMRound
    @Published var roundID = 0
    @Published var stage: Stage = .waiting
    @Published var dropped: EMAnimal?
    @Published var dropAt: CGPoint?
    @Published var hop: (from: CGPoint, to: CGPoint, start: Date)?
    @Published var reveal = false
    @Published var said: String?
    @Published var soft: String?
    @Published var stickers: [(look: EMLook, at: CGPoint)] = []
    @Published var cam: (rect: CGRect, fill: Bool, id: Int) = (LH.world, true, 0)
    @Published var tLeft: Double = 0
    @Published var perQ: Double = 0
    @Published var clockOn = false
    private var recent: [String] = []
    private var softID = 0

    init() {
        let a = EM.byID["kangaroo"] ?? EM.deck.first ?? EMAnimal(id: "x", look: .emoji("🦘"), name: "Kangaroo", fame: 1, cont: true, homes: ["Oceania"], biome: nil, star: nil, twins: [], fact: "", parts: [])
        round = EMRound(kind: .pair, animal: a, tray: [a], pair: ["Africa", "Oceania"], camera: LH.world, fill: false, line: "", spoken: "")
        super.init(key: GameID.zooFerry.rawValue)
        #if DEBUG
        if Self.probing { return }    // the self-check's own probe model (below)
        #endif
        EM.warmUp()
        #if DEBUG
        // The checks are main-actor work (the atlas, the deck's caches), so they can't simply move to
        // a background queue: they run after the game is up, a slice at a time, on a separate probe
        // model (its rounds are never shown), so the splash and the first rounds aren't held up.
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil {
            Task { @MainActor in
                try? await Task.sleep(nanoseconds: 1_500_000_000)
                let t0 = Date()
                LH.selfCheckContinents()
                try? await Task.sleep(nanoseconds: 50_000_000)
                await emSelfCheck()
                try? await Task.sleep(nanoseconds: 50_000_000)
                Self.probing = true
                let probe = MenagerieModel()
                Self.probing = false
                await probe.selfCheckRounds()
                print(String(format: "SELFCHECK menagerie took %.1f s (in slices, after launch)", Date().timeIntervalSince(t0)))
            }
        }
        #endif
    }
    #if DEBUG
    private static var probing = false
    #endif

    // Aids that fade as the child grows.
    var tintAlpha: Double { ramp(1, 0, from: 2.5, to: 5) }
    var hoverVoice: Bool { d < 4 && (round.kind == .pair || round.kind == .continent) }
    var biomeHint: Bool { d < 7 }

    override func onBegin() { recent = []; stickers = []; next() }

    func next() {
        round = makeRound()
        stage = .waiting; dropped = nil; dropAt = nil; hop = nil; reveal = false; said = nil; soft = nil
        cam = (round.camera, round.fill, cam.id + 1)
        perQ = d < 9.6 ? 0 : paced(ramp(30, 14, from: 9.6, to: 12)); tLeft = perQ   // relaxed timing stretches the clock
        clockOn = false
        roundID += 1
        let id = roundID
        let start = { [weak self] in
            guard let self, self.roundID == id, self.phase == .playing else { return }
            self.clockOn = true
        }
        if d < 6 { LibraryVoice.say(round.spoken, then: start) }
        else { DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { start() } }
    }

    func tick(_ dt: Double) {
        guard phase == .playing, stage == .waiting, perQ > 0, clockOn else { return }
        tLeft -= dt
        if tLeft <= 0 {
            stage = .wrong; said = "Too slow — the \(round.animal.lower) wandered off!"
            dropped = round.animal
            miss(reason: "The animals got away!", delay: 2.6)
            showAnswer(from: nil)
        }
    }

    // MARK: Rounds

    private func fresh(_ pool: [EMAnimal]) -> EMAnimal {
        var pool = pool
        #if DEBUG
        // LUDUS_EM_ANIMAL=id,id narrows every pool to those animals (for screenshots).
        if let ids = ProcessInfo.processInfo.environment["LUDUS_EM_ANIMAL"]?.split(separator: ",").map(String.init) {
            let only = pool.filter { ids.contains($0.id) }
            if !only.isEmpty { pool = only }
        }
        #endif
        let ok = pool.filter { !recent.contains($0.id) }
        guard let pick = (ok.isEmpty ? pool : ok).dicePick() ?? EM.deck.dicePick() else {
            return EMAnimal(id: "kangaroo", look: .emoji("🦘"), name: "Kangaroo", fame: 1, cont: true, homes: ["Oceania"],
                            biome: nil, star: nil, twins: [], fact: "Kangaroos hop across Australia, in Oceania.", parts: [.country("Australia", lat: nil, lon: nil)])
        }
        recent.append(pick.id); if recent.count > 8 { recent.removeFirst() }
        return pick
    }

    private var fameCap: Int { d < 3.3 ? 1 : (d < 4.8 ? 2 : 3) }

    func makeRound() -> EMRound {
        var k = tier([1, 2.5, 4.5, 6.5, 8])
        #if DEBUG
        // LUDUS_EM_KIND=pair|continent|biome|country|trap|top forces a round kind (for screenshots):
        // trap = the top tier as dealt (a trap round or a reversed one), top = the reversed round.
        if let f = ProcessInfo.processInfo.environment["LUDUS_EM_KIND"],
           let i = ["pair", "continent", "biome", "country", "trap", "top"].firstIndex(of: f) { k = i }
        #endif
        switch k {
        case 0: return d < 3.5 ? pairRound() : continentRound()     // review at today's level, not Gradus I
        case 1: return continentRound()
        case 2: return biomeRound()
        case 3: return countryRound()
        case 5: return reverseRound()
        default:
            if LudusDice.coin(), let t = trapRound() { return t }
            return reverseRound()
        }
    }

    static let neighbours: [String: [String]] = [
        "Africa": ["Asia", "Europe", "South America", "Oceania"],
        "Asia": ["Africa", "Europe", "Oceania"],
        "Oceania": ["Asia", "Africa", "Antarctica"],
        "North America": ["South America", "Europe"],
        "South America": ["North America", "Africa", "Antarctica"],
        "Europe": ["Africa", "Asia"],
        "Antarctica": ["Oceania", "South America", "Africa"],
    ]

    /// Gradus I: two big continents, the iconic animals.
    func pairRound(_ forced: EMAnimal? = nil) -> EMRound {
        let pool = EM.deck.filter { $0.cont && $0.fame == 1 }
        let a = forced ?? fresh(pool)
        let home = a.homes.max { (EM.stats(a).continentShare[$0] ?? 0) < (EM.stats(a).continentShare[$1] ?? 0) } ?? a.homes[0]
        let wrong = (Self.neighbours[home] ?? []).filter { !EM.livesOn(a, $0) }.dicePick() ?? "Europe"
        let pair = LudusDice.coin() ? [home, wrong] : [wrong, home]
        var cam: CGRect
        if pair.contains("Antarctica") {
            let o = EM.region(pair.first { $0 != "Antarctica" }!)
            cam = o.union(CGRect(x: o.minX, y: LH.iceTop + 40, width: o.width, height: 1))
        } else { cam = EM.region(pair[0]).union(EM.region(pair[1])) }
        cam = cam.insetBy(dx: -12, dy: -12)
        let the = a.lower
        return EMRound(kind: .pair, animal: a, tray: [a], pair: pair, camera: cam, fill: false,
                       line: "Does it live in \(pair[0]) or \(pair[1])?",
                       spoken: "The \(the) escaped! Does it live in \(pair[0]), or in \(pair[1])?")
    }

    /// Any continent, on the whole (pannable) world.
    func continentRound(_ forced: EMAnimal? = nil) -> EMRound {
        let pool = EM.deck.filter { $0.cont && $0.fame <= fameCap }
        let a = forced ?? fresh(pool)
        return EMRound(kind: .continent, animal: a, tray: [a], camera: worldStart(), fill: true,
                       line: "Drop it on the continent where it lives.",
                       spoken: "The \(a.lower) escaped! Which continent is its home?")
    }

    /// Habitats: the map is tinted by biome; drop it in its habitat, in its part of the world.
    func biomeRound(_ forced: EMAnimal? = nil) -> EMRound {
        let cap = d < 5.6 ? 2 : 3
        let pool = EM.deck.filter { $0.biome != nil && $0.fame <= cap }
        let a = forced ?? fresh(pool)
        let b = a.biome!
        let hint = biomeHint
        return EMRound(kind: .biome, animal: a, tray: [a], camera: worldStart(), fill: true,
                       line: hint ? "Take it home to \(b.spoken)!" : "Drop it in its habitat.",
                       spoken: hint ? "Take the \(a.lower) home to \(b.spoken)!" : "Where is the \(a.lower)'s habitat?")
    }

    /// Countries for famous natives — zoomed to the region.
    func countryRound(_ forced: EMAnimal? = nil) -> EMRound {
        let pool = EM.deck.filter { $0.star != nil && $0.fame <= (d < 7.5 ? 2 : 3) }
        let a = forced ?? fresh(pool)
        return EMRound(kind: .country, animal: a, tray: [a], camera: countryCamera(a.star!, jitter: true), fill: false,
                       line: "Which country is its home?",
                       spoken: "The \(a.lower) escaped! Which country is its home?")
    }

    /// A look-alike: drop THIS one — not its twin — where it lives.
    func trapRound(_ forced: EMAnimal? = nil) -> EMRound? {
        let pool = EM.deck.filter { !EM.twins(of: $0).isEmpty }
        guard let a = forced ?? (pool.isEmpty ? nil : fresh(pool)), let t = EM.twins(of: a).dicePick() else { return nil }
        var box = EM.stats(a).box.union(EM.stats(t).box)
        if box.width > 640 || a.polar || t.polar { box = worldStart() }
        var cam = box.width > 640 ? box : box.insetBy(dx: -max(20, box.width * 0.15), dy: -max(20, box.height * 0.15))
        if cam.width > 420 { cam = LH.world.offsetBy(dx: cam.midX - LH.world.midX, dy: 0) }   // far apart: the whole (pannable) world
        return EMRound(kind: .trap, animal: a, tray: [a], twin: t, camera: cam, fill: cam.width > 420,
                       line: "Not the \(t.lower)! Where does it live?",
                       spoken: "Careful! The \(a.lower), not the \(t.lower). Where does it live?")
    }

    /// "Who lives here?" — a place glows; drag the one animal (of 3–4) that lives there onto it.
    func reverseRound() -> EMRound {
        let n = rampInt(3, 4, from: 8, to: 10)
        let byCountry = d >= 8.5 && LudusDice.coin()     // well before the clock (9.6)
        var answer: EMAnimal, place: EMPlace, cam: CGRect
        var distract: [EMAnimal]
        if byCountry {
            let pool = EM.deck.filter { $0.star != nil }
            answer = fresh(pool)
            let c = answer.star!
            place = .country(c)
            cam = countryCamera(c, jitter: false)
            distract = EM.deck.filter { !EM.livesIn($0, country: c) && $0.id != answer.id }
            // Hardest distractors first: the twins, then animals of the same continent.
            let cont = EM.continent(at: GeoAtlas.named(c).map(LH.pin) ?? .zero) ?? ""
            distract = ranked(distract, answer, cont)
        } else {
            let pool = EM.deck.filter { $0.cont }
            answer = fresh(pool)
            let c = answer.homes.dicePick()!
            place = .continent(c)
            cam = EM.region(c).insetBy(dx: -30, dy: -30)
            if c == "Antarctica" { cam = CGRect(x: 250, y: LH.iceTop - 200, width: 500, height: 290) }
            distract = EM.deck.filter { $0.cont && !EM.livesOn($0, c) }
            distract = ranked(distract, answer, "")
        }
        // Keep the top few hard ones, then mix (so the same twin isn't always the trap).
        let top = Array(distract.prefix(6)).diceShuffled()
        var tray = [answer]
        for x in top + distract.diceShuffled() where tray.count < n && !tray.contains(x) && !tray.contains(where: { $0.look == x.look }) {
            tray.append(x)
        }
        tray = tray.diceShuffled()
        let where_ = EM.place(place.name)
        return EMRound(kind: .reverse, animal: answer, tray: tray, place: place, camera: cam, fill: false,
                       line: "Who lives in \(where_)? Drag it there.",
                       spoken: "Who lives in \(where_)? Drag that animal onto it.")
    }
    /// Hardest first: each scored once, in deck order (the random part through LudusDice), then a
    /// stable sort, so LUDUS_SEED ranks them as Android does.
    private func ranked(_ xs: [EMAnimal], _ a: EMAnimal, _ cont: String) -> [EMAnimal] {
        xs.enumerated().map { ($0.element, s($0.element, a, cont), $0.offset) }
            .sorted { $0.1 != $1.1 ? $0.1 > $1.1 : $0.2 < $1.2 }.map(\.0)
    }
    /// Distractor score: twins first, then the same continent, then the rest.
    private func s(_ x: EMAnimal, _ a: EMAnimal, _ cont: String) -> Int {
        (EM.twins(of: a).contains(x) ? 10 : 0) + (!cont.isEmpty && EM.livesOn(x, cont) ? 3 : 0) + LudusDice.int(0...2)
    }

    /// The whole world, starting with a random side in view (so the middle isn't the answer).
    private func worldStart() -> CGRect {
        LH.world.offsetBy(dx: [-250, 0, 0, 260, 400].dicePick()!, dy: 0)
    }

    /// A country's continent (or, for a small one, its neighbourhood) — off-centre if `jitter`.
    func countryCamera(_ name: String, jitter: Bool) -> CGRect {
        guard let c = GeoAtlas.named(name) else { return LH.world }
        let pin = LH.pin(c)
        let cont = EM.continent(at: pin) ?? c.continent
        var cam = EM.region(cont)
        let mb = LH.mainBox(c)
        if name == "Russia" || name == "Canada" || name == "United States" { cam = cam.union(mb) }
        // Only a tiny country gets a closer look — and never so close that it's the only land in view.
        if max(mb.width, mb.height) < cam.width * 0.04 {
            let w = max(cam.width * 0.6, mb.width * 10), h = max(cam.height * 0.6, mb.height * 10)
            cam = CGRect(x: mb.midX - w / 2, y: mb.midY - h / 2, width: w, height: h)
        }
        if jitter {
            cam = cam.offsetBy(dx: CGFloat(LudusDice.double(-0.15...0.15)) * cam.width, dy: CGFloat(LudusDice.double(-0.12...0.12)) * cam.height)
            if !cam.insetBy(dx: cam.width * 0.08, dy: cam.height * 0.08).contains(pin) {
                cam = cam.offsetBy(dx: pin.x - cam.midX, dy: pin.y - cam.midY)
            }
        }
        return cam
    }

    // MARK: Judging

    enum Verdict { case right, wrong(String), soft(String) }

    func judge(_ x: EMAnimal, _ p: CGPoint, tol: CGFloat) -> Verdict {
        let r = round, a = round.animal
        switch r.kind {
        case .pair:
            let cs = EM.continents(at: p, tol: tol)
            guard !cs.isEmpty else { return .soft("Drop it on \(r.pair[0]) or \(r.pair[1])!") }
            if cs.contains(where: a.homes.contains) || EM.inRange(a, p, tol: tol) { return .right }
            if let w = cs.first(where: r.pair.contains) { return .wrong("That's \(w)!") }
            return .soft("Drop it on \(r.pair[0]) or \(r.pair[1])!")
        case .continent:
            let cs = EM.continents(at: p, tol: tol)
            guard let c = cs.first else { return .soft("Splash! That's the sea — drop it on land.") }
            if cs.contains(where: a.homes.contains) || EM.inRange(a, p, tol: tol) { return .right }
            return .wrong("That's \(c)!")
        case .biome:
            let b = a.biome ?? .forest
            let onLand = EM.countryName(at: p, tol: tol) != nil || p.y >= LH.iceTop || (a.arctic && EM.inArcticZone(p))
            guard onLand else { return .soft("Splash! That's the sea — drop it on land.") }
            for q in EM.ring(p, tol) where EM.inRange(a, q) {
                let bq = (a.arctic && EM.countryName(at: q) == nil) ? EMBiome.polar : EM.biome(at: q)
                if bq == b { return .right }
            }
            let here = EM.biome(at: p)
            if here != b { return .wrong("That's \(here.label.lowercased())\(here == .forest || here == .grassland ? " land" : "")!") }
            return .wrong("Right habitat — wrong part of the world!")
        case .country, .trap:
            guard var n = EM.countryName(at: p, tol: tol) else {
                if p.y >= LH.iceTop { return a.polar ? .right : .wrong("That's Antarctica!") }
                return .soft("Splash! That's the sea — drop it on land.")
            }
            if n == "Galápagos" { n = "Ecuador" }
            if a.countries.contains(n) || EM.stats(a).countries.contains(n) || EM.inRange(a, p, tol: tol) { return .right }
            if let t = r.twin, EM.livesIn(t, country: n) {
                return .wrong("That's \(EM.place(n)) — where the \(t.lower) lives!")
            }
            return .wrong("That's \(EM.place(n))!")
        case .reverse:
            guard let place = r.place else { return .soft("") }
            let inPlace: Bool
            switch place {
            case .continent(let c): inPlace = EM.continents(at: p, tol: tol).contains(c)
            case .country(let c):
                let n = EM.countryName(at: p, tol: tol)
                inPlace = n == c || (c == "Ecuador" && n == "Galápagos")
            }
            guard inPlace else { return .soft("Drop it on the glowing \(place.name)!") }
            if x == a { return .right }
            return .wrong("The \(x.lower) doesn't live in \(EM.place(place.name))!")
        }
    }

    /// An animal is dropped at map point `p` (`tol` = a fingertip, in map units).
    func drop(_ x: EMAnimal, at p: CGPoint, tol: CGFloat) {
        guard phase == .playing, stage == .waiting else { return }
        let verdict = judge(x, p, tol: tol)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_BOT"] != nil {
            print("MENAGERIE d=\(String(format: "%.1f", d)) \(round.kind) \(round.animal.id) drop \(x.id) at \(LH.lat(p.y).rounded()),\(LH.lon(p.x).rounded()) → \(verdict)")
        }
        #endif
        switch verdict {
        case .soft(let msg):
            Sfx.play(.tick); Haptics.light()
            softID += 1
            let id = softID
            withAnimation(.easeOut(duration: 0.2)) { soft = msg }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) { [weak self] in
                guard let self, self.softID == id else { return }
                withAnimation(.easeIn(duration: 0.3)) { self.soft = nil }
            }
        case .right:
            // Scored at once (a pause can't undo it); the show follows, tied to this round.
            soft = nil
            land(x, p)
            hit()
            stickers.append((x.look, p))
            if stickers.count > 14 { stickers.removeFirst() }
            later(0.35) { m in
                withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { m.stage = .right; m.reveal = true }
                m.said = m.round.animal.fact
                Sfx.play(.sparkle)
                m.later(2.1) { $0.next() }
            }
        case .wrong(let msg):
            soft = nil
            land(x, p)
            miss(reason: "The animals got away!", delay: 4.0)
            later(0.35) { m in
                withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { m.stage = .wrong }
                m.said = msg
                #if DEBUG
                // LUDUS_PACE: the wrong drop's ✗ and line are up (a capture can freeze on it).
                if ArcadeModel.paceLog { print("[Zoo] wrong"); fflush(stdout); LudusFreeze.see("[Zoo] wrong") }
                #endif
                m.showAnswer(from: p)
            }
        }
    }

    /// Runs `f` after `t` seconds — only if still playing the SAME round (a pause re-deals; a stale
    /// callback must never touch the new round).
    private func later(_ t: Double, _ f: @escaping (MenagerieModel) -> Void) {
        let id = roundID
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.phase == .playing, self.roundID == id else { return }
            f(self)
        }
    }

    private func land(_ x: EMAnimal, _ p: CGPoint) {
        dropped = x; dropAt = p; stage = .landing
        Sfx.play(.thud); Haptics.tap(0.5)
    }

    /// The true range lights up, the map flies there, and the right animal hops home.
    private func showAnswer(from p: CGPoint?) {
        let a = round.animal
        later(1.0) { _ in
            let b: EMBiome? = self.round.kind == .biome ? a.biome : nil
            var pin = EM.homePin(a, biome: b)
            if case .some(.continent(let c)) = self.round.place, let q = EM.stats(a).points.first(where: { EM.continent(at: $0) == c }) {
                pin = EM.homePin(a, near: q)
            }
            if case .some(.country(let c)) = self.round.place, let q = EM.stats(a).points.first(where: { EM.countryName(at: $0) == c || (c == "Ecuador" && EM.countryName(at: $0) == "Galápagos") }) {
                pin = q
            }
            // Show the whole range (or the glowing place), unless it already fills the view.
            if self.round.kind != .reverse {
                let box = EM.stats(a).box
                var r = box.width > 600 ? LH.world.offsetBy(dx: (pin.x - 500), dy: 0)
                                        : box.insetBy(dx: -max(24, box.width * 0.25), dy: -max(24, box.height * 0.25))
                if r.width < 170 { r = r.insetBy(dx: -(170 - r.width) / 2, dy: 0) }
                if r.height < 170 { r = r.insetBy(dx: 0, dy: -(170 - r.height) / 2) }
                self.cam = (r, box.width > 600, self.cam.id + 1)
            }
            withAnimation(.easeInOut(duration: 0.4)) { self.reveal = true }
            self.dropped = a
            self.hop = (p ?? pin, pin, Date().addingTimeInterval(0.5))
            self.said = a.fact
            Sfx.play(.sparkle)
        }
        later(4.2) { m in if !m.dying { m.next() } }
    }

    // MARK: Bot

    override func botAct(correct: Bool) {
        guard stage == .waiting else { return }
        let r = round, a = round.animal
        if correct {
            switch r.kind {
            case .reverse:
                drop(a, at: placePin(r.place!, for: a), tol: 3)
            case .biome: drop(a, at: EM.homePin(a, biome: a.biome), tol: 3)
            case .country, .trap:
                if let s = a.star, let c = GeoAtlas.named(s), r.kind == .country { drop(a, at: LH.pin(c), tol: 3) }
                else { drop(a, at: EM.homePin(a), tol: 3) }
            default: drop(a, at: EM.homePin(a), tol: 3)
            }
        } else {
            if r.kind == .reverse, let x = r.tray.first(where: { $0 != a }) { drop(x, at: placePin(r.place!, for: a), tol: 3) }
            else { drop(a, at: wrongPoint(), tol: 3) }
        }
    }

    func placePin(_ place: EMPlace, for a: EMAnimal) -> CGPoint {
        switch place {
        case .continent(let c):
            if let q = EM.stats(a).points.first(where: { EM.continent(at: $0) == c }) { return EM.homePin(a, near: q) }
            return EM.anchor(c)
        case .country(let c):
            if c == "Ecuador", a.parts.contains(where: { if case .galapagos = $0 { return true }; return false }) { return EM.galapagosCentre }
            return GeoAtlas.named(c).map(LH.pin) ?? EM.anchor("Africa")
        }
    }

    /// A plainly wrong (but on-land, on-target-area) drop for the bot.
    func wrongPoint() -> CGPoint {
        let r = round, a = round.animal
        switch r.kind {
        case .pair: return EM.anchor(r.pair.first { !a.homes.contains($0) } ?? "Europe")
        case .reverse: return placePin(r.place!, for: a)
        case .biome:
            let probes: [(Double, Double)] = [(23, 10), (-5, -62), (75, -40), (33, 88), (-2, 36), (51, 10)]
            for (la, lo) in probes.botShuffled() {
                let p = LH.point(lat: la, lon: lo)
                if case .wrong = judge(a, p, tol: 3) { return p }
            }
            return LH.point(lat: 23, lon: 10)
        case .country, .trap:
            let cont = EM.continent(at: EM.homePin(a)) ?? "Africa"
            if let c = GeoAtlas.countries.filter({ LH.continent(of: $0) == cont && !EM.livesIn(a, country: $0.name) && !EM.inRange(a, LH.pin($0), tol: 4) }).botPick() {
                return LH.pin(c)
            }
            return EM.anchor(cont == "Africa" ? "Europe" : "Africa")
        default:
            let c = LH.continents.filter { !EM.livesOn(a, $0) }.botPick() ?? "Antarctica"
            return EM.anchor(c)
        }
    }

    #if DEBUG
    /// Every round kind, many times: the answer's own pin judges right, a plainly wrong drop judges
    /// wrong, and a reverse tray holds exactly one animal that lives in the place.
    private func selfCheckRounds() async {
        var fails = 0, n = 0
        func fail(_ s: String) { fails += 1; if fails < 30 { print("SELFCHECK FAIL menagerie round: \(s)") } }
        let saved = round
        for a in EM.deck {
            try? await Task.sleep(nanoseconds: 2_000_000)   // a slice per animal: the game keeps running
            var makers: [() -> EMRound?] = []
            if a.cont && a.fame == 1 { makers.append { self.pairRound(a) } }
            if a.cont { makers.append { self.continentRound(a) } }
            if a.biome != nil { makers.append { self.biomeRound(a) } }
            if a.star != nil { makers.append { self.countryRound(a) } }
            if !EM.twins(of: a).isEmpty { makers.append { self.trapRound(a) } }
            for mk in makers {
                for _ in 0..<3 {
                    guard let r = mk() else { continue }
                    round = r; n += 1
                    var pin: CGPoint
                    switch r.kind {
                    case .biome: pin = EM.homePin(a, biome: a.biome)
                    case .country: pin = GeoAtlas.named(a.star!).map(LH.pin) ?? EM.homePin(a)
                    default: pin = EM.homePin(a)
                    }
                    if case .right = judge(a, pin, tol: 2) {} else { fail("\(a.id) \(r.kind) home pin not right") }
                    let w = wrongPoint()
                    if case .right = judge(a, w, tol: 2) { fail("\(a.id) \(r.kind) wrong point judged right") }
                    if r.kind == .pair, r.pair.filter({ EM.livesOn(a, $0) }).count != 1 { fail("\(a.id) pair \(r.pair)") }
                }
            }
        }
        for i in 0..<400 {
            if i % 20 == 0 { try? await Task.sleep(nanoseconds: 2_000_000) }
            let r = reverseRound()
            round = r; n += 1
            guard let place = r.place else { continue }
            let lives = r.tray.filter { x in
                switch place {
                case .continent(let c): return EM.livesOn(x, c)
                case .country(let c): return EM.livesIn(x, country: c)
                }
            }
            if lives != [r.animal] { fail("reverse \(place.name): \(lives.map(\.id)) live there, tray \(r.tray.map(\.id))") }
            if case .right = judge(r.animal, placePin(place, for: r.animal), tol: 2) {} else { fail("reverse \(place.name) pin for \(r.animal.id)") }
        }
        round = saved
        print("SELFCHECK menagerie rounds \(fails == 0 ? "OK" : "FAILED (\(fails))"): \(n) rounds")
    }
    #endif
}

// MARK: - Camera

/// A view of the (sideways-wrapping) map: a centre and a zoom.
struct EMCam {
    var center: CGPoint
    var scale: CGFloat
    var size: CGSize
    func view(_ p: CGPoint) -> CGPoint { CGPoint(x: (p.x - center.x) * scale + size.width / 2, y: (p.y - center.y) * scale + size.height / 2) }
    func map(_ v: CGPoint) -> CGPoint { CGPoint(x: (v.x - size.width / 2) / scale + center.x, y: (v.y - size.height / 2) / scale + center.y) }
    var visible: CGRect { CGRect(x: center.x - size.width / 2 / scale, y: center.y - size.height / 2 / scale, width: size.width / scale, height: size.height / scale) }
    /// The copy of a map point nearest the middle of the view (the map wraps every 1000).
    func near(_ p: CGPoint) -> CGPoint {
        let k = ((center.x - p.x) / 1000).rounded()
        return CGPoint(x: p.x + k * 1000, y: p.y)
    }

    static func fit(_ r: CGRect, fill: Bool, _ size: CGSize) -> EMCam {
        // The fit reads the box as at most 1.25× as tall as wide, so a taller box (a phone with
        // shorter system bars) shows a little more sea above and below, not a bigger map.
        let sw = size.width / max(r.width, 1), sh = min(size.height, size.width * 1.25) / max(r.height, 1)
        // Fit, but a wide view may lose a sliver at the sides (the map pans sideways) — never top or bottom.
        var s = fill ? max(sw, sh) : (sw < sh ? min(sh, sw * 1.12) : sh)
        s = min(s, 9)
        return EMCam(center: CGPoint(x: r.midX, y: r.midY), scale: s, size: size).clamped()
    }
    /// Keeps the view on the map vertically (Arctic to the Antarctic ice).
    func clamped() -> EMCam {
        var c = self
        let h2 = size.height / 2 / scale
        let lo = 36 + h2, hi = LH.iceTop + 64 - h2
        c.center.y = lo > hi ? (36 + LH.iceTop + 64) / 2 : min(max(center.y, lo), hi)
        return c
    }
}

// MARK: - View

struct MenagerieView: View {
    let onClose: () -> Void
    @StateObject private var m = MenagerieModel()
    @State private var camFrom: EMCam?
    @State private var camStart = Date.distantPast
    @State private var camTo: (rect: CGRect, fill: Bool)?
    @State private var pan: CGPoint = .zero            // map units added to the camera centre
    @State private var panStart: CGPoint?
    @State private var mapFrame: CGRect = .zero
    @State private var dragging: EMAnimal?
    @State private var dragPoint: CGPoint = .zero      // "em" space
    @State private var hover: String?
    @State private var autoPan: CGFloat = 0
    @State private var bob = false

    var body: some View {
        ArcadeShell(model: m, spec: GameID.zooFerry.spec ?? GameSpec(title: "The Escaped Menagerie", mechanic: "", premise: "", game: .zooFerry),
                    accent: Lu.tangerine, onClose: onClose, backdrop: { EMBackdrop(paused: m.phase != .playing) }) {
            GeometryReader { root in
                ZStack {
                    VStack(spacing: 8) {
                        HUDSpace(56)
                        card
                        mapArea
                            .background(GeometryReader { g in
                                Color.clear.onAppear { mapFrame = g.frame(in: .named("em")) }
                                    .onChange(of: g.frame(in: .named("em"))) { mapFrame = $0 }
                            })
                            // At most 1.25× as tall as wide (as on Android); spare height stays below it.
                            .frame(maxHeight: (root.size.width - 20) * 1.25)
                            .frame(maxHeight: .infinity, alignment: .top)
                        wagon.frame(height: m.round.tray.count > 1 ? 138 : 124)
                    }
                    .padding(.horizontal, 10).padding(.bottom, 4)
                    dragToken
                    #if DEBUG
                    if let g = ProcessInfo.processInfo.environment["LUDUS_EM_GALLERY"] { EMGallery(page: Int(g) ?? 0) }
                    #endif
                }
                .frame(width: root.size.width, height: root.size.height)
            }
            .coordinateSpace(name: "em")
        }
        .task {
            // (The accumulator is a local: as @State, writing it 30 times a second re-rendered the
            // whole game forever, paused or not.)
            var last = Date(), tickAcc = 0.0
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 33_000_000)
                let now = Date(); let dt = now.timeIntervalSince(last); last = now
                guard m.phase == .playing else { tickAcc = 0; continue }
                if autoPan != 0, dragging != nil {
                    let s = cam(now).scale
                    pan.x += autoPan * 300 / s * CGFloat(dt)
                }
                tickAcc += dt
                if tickAcc >= 0.1 { m.tick(tickAcc); tickAcc = 0 }
            }
        }
        .onChange(of: m.cam.id) { _ in
            camFrom = cam(Date()); camTo = (m.cam.rect, m.cam.fill); camStart = Date(); pan = .zero
        }
        .onChange(of: m.roundID) { _ in resetTouch() }
        .onChange(of: m.phase) { p in
            resetTouch()      // a drag cut short by a pause must not stay "held"
            // The bob's forever-animation lives on the animal's rotation alone (see trayAnimal): set in a
            // withAnimation it also caught the wagon's slide-in when play began with a new round, and
            // the wagon could rock forever between its place and below the screen.
            bob = p == .playing && !LudusMotion.reduced
        }
    }
    @State private var lastPan = Date.distantPast

    private func resetTouch() {
        dragging = nil; hover = nil; autoPan = 0; panStart = nil
    }

    /// The camera at a moment: easing from where it was to the round's view, plus the child's pan.
    private func cam(_ now: Date) -> EMCam {
        let size = mapFrame.size == .zero ? CGSize(width: 370, height: 480) : mapFrame.size
        let to = EMCam.fit(camTo?.rect ?? m.cam.rect, fill: camTo?.fill ?? m.cam.fill, size)
        var c = to
        if let from = camFrom {
            let t = LH.smooth(now.timeIntervalSince(camStart) / 0.75)
            // Fly the short way round the wrapping world.
            let fx = from.center.x + ((to.center.x - from.center.x) / 1000).rounded() * 1000
            c.center = CGPoint(x: fx + (to.center.x - fx) * t, y: from.center.y + (to.center.y - from.center.y) * t)
            c.scale = from.scale * pow(to.scale / max(from.scale, 0.01), t)
        }
        c.center.x += pan.x; c.center.y += pan.y
        c.size = size
        return c.clamped()
    }

    // MARK: The call card

    private var card: some View {
        let r = m.round
        return HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(r.kind == .reverse ? "WHO LIVES HERE?" : "ESCAPED!")
                        .font(luFont(13, .black)).tracking(1.5).foregroundStyle(.white)
                        .padding(.horizontal, 6).padding(.vertical, 2)
                        .background(Capsule().fill(Color(hex: r.kind == .reverse ? 0x3d7a4a : 0xb23a26)))
                    if r.kind == .biome, m.biomeHint, let b = r.animal.biome {
                        Text("\(b.icon) \(b.label)").font(luFont(13, .heavy)).foregroundStyle(Color(hex: lhInk))
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(Capsule().fill(Color(hex: b.hex).opacity(0.55)))
                    }
                }
                Text(r.kind == .reverse ? EM.place(r.place?.name ?? "") : r.animal.name)
                    .font(luSerif(r.animal.name.count > 15 ? 22 : 26, .black)).foregroundStyle(Color(hex: lhInk))
                    .lineLimit(1).minimumScaleFactor(0.7)
                Text(r.line).font(luFont(14, .bold)).foregroundStyle(Color(hex: lhInkSoft))
                    .lineLimit(2).minimumScaleFactor(0.7)
            }
            .accessibilityElement(children: .combine)
            Spacer(minLength: 0)
            if let t = r.twin {
                ZStack {
                    EMAnimalPic(look: t.look, size: 40).opacity(0.75)
                    Path { p in p.move(to: CGPoint(x: 4, y: 4)); p.addLine(to: CGPoint(x: 40, y: 40)) }
                        .stroke(Color(hex: 0xb23a26), style: StrokeStyle(lineWidth: 4, lineCap: .round)).frame(width: 44, height: 44)
                }
                .frame(width: 44, height: 44)
            }
            LibrarySpeakerButton(size: 42) { LibraryVoice.say(r.spoken) }
        }
        .padding(.horizontal, 14).padding(.vertical, 9)
        .frame(maxWidth: .infinity, minHeight: 84)
        .background(LHParchment())
        .overlay(alignment: .bottom) {
            if m.perQ > 0 && m.stage == .waiting {
                LHPatienceBar(left: m.clockOn ? m.tLeft : m.perQ, total: m.perQ).padding(.horizontal, 16).padding(.bottom, 5)
            }
        }
        .id(m.roundID)
        .transition(.asymmetric(insertion: .scale(scale: 0.9, anchor: .top).combined(with: .opacity), removal: .opacity))
        .animation(.spring(response: 0.4, dampingFraction: 0.75), value: m.roundID)
    }

    // MARK: The map

    private var mapArea: some View {
        GameClock(m.phase) { now in
            let c = cam(now)
            ZStack {
                Canvas { ctx, _ in draw(&ctx, c, now) }
                stickers(c)
                labels(c)
                landed(c, now)
                if m.round.kind == .biome { legend.frame(maxHeight: .infinity, alignment: .top).padding(.top, 6) }
                if m.round.fill { chevrons }
                bubble
            }
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x9c7b33), lineWidth: 3))
            .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 8)
                .onChanged { g in
                    guard m.phase == .playing else { return }
                    if panStart == nil { panStart = pan }
                    let s = cam(Date()).scale
                    let start = panStart ?? pan
                    pan = CGPoint(x: start.x - g.translation.width / s, y: start.y - g.translation.height / s)
                    lastPan = Date()
                }
                .onEnded { _ in panStart = nil; lastPan = Date() })
            .simultaneousGesture(SpatialTapGesture().onEnded { v in
                // A tap drops the (single) escaped animal right there — easier than a drag for little hands —
                // but never the tail end of a pan.
                guard m.round.tray.count == 1, m.stage == .waiting, panStart == nil,
                      Date().timeIntervalSince(lastPan) > 0.35 else { return }
                let cc = cam(Date())
                m.drop(m.round.animal, at: cc.map(v.location), tol: 14 / cc.scale)
            })
        }
    }

    private func draw(_ ctx: inout GraphicsContext, _ cam: EMCam, _ now: Date) {
        let size = cam.size
        ctx.fill(Path(CGRect(origin: .zero, size: size)),
                 with: .linearGradient(Gradient(colors: [Color(hex: 0x6fb6d6), Color(hex: 0x3f87b3)]), startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
        let vis = cam.visible
        let lo = Int(floor((vis.minX + 10) / 1000)), hi = Int(floor((vis.maxX - 1) / 1000))
        for k in lo...max(lo, hi) {
            var c = ctx
            c.translateBy(x: size.width / 2, y: size.height / 2)
            c.scaleBy(x: cam.scale, y: cam.scale)
            c.translateBy(x: -cam.center.x + CGFloat(k) * 1000, y: -cam.center.y)
            drawWorld(c, cam, vis.offsetBy(dx: -CGFloat(k) * 1000, dy: 0), now)
        }
        // Biome glyphs in view space (crisp at any zoom).
        if m.round.kind == .biome {
            var glyph: [EMBiome: GraphicsContext.ResolvedText] = [:]
            for b in EMBiome.allCases { glyph[b] = ctx.resolve(Text(b.icon).font(.system(size: 11))) }
            let every = max(1, Int((26 / (22 * cam.scale)).rounded(.up)))
            for g in EMGlyphs.all where g.1 != .polar && g.2 % every == 0 && g.3 % every == 0 {
                let v = cam.view(cam.near(g.0))
                guard v.x > -8, v.x < size.width + 8, v.y > -8, v.y < size.height + 8, let t = glyph[g.1] else { continue }
                ctx.draw(t, at: v)
            }
        }
    }

    private func drawWorld(_ c: GraphicsContext, _ cam: EMCam, _ vis: CGRect, _ now: Date) {
        let r = m.round
        let line = 0.7 / cam.scale
        let parchment = Color(hex: 0xe9dcb8)
        let pulse = 0.5 + 0.5 * sin(now.timeIntervalSinceReferenceDate * 4)

        // Arctic sea ice (the polar bear's hunting ground).
        let polar = EM.biomePolys[.polar] ?? []
        for p in polar { c.fill(p, with: .color(Color.white.opacity(r.kind == .biome ? 0.55 : 0.22))) }

        // Land.
        switch r.kind {
        case .biome:
            var cl = c
            cl.clip(to: EM.landPath)
            for b in EMBiome.allCases {
                if let path = EM.biomeRegion[b] { cl.fill(path, with: .color(Color(hex: b.hex))) }
            }
            LH.drawLand(c, visible: vis, line: line, stroke: .black.opacity(0.22)) { _, _ in nil }
        case .pair:
            let style: (String) -> Color = { k in
                r.pair.contains(k) ? Color(hex: LH.hex(k)).opacity(self.hover == k ? 1 : 0.88) : Color(hex: 0xb9b2a0).opacity(0.55)
            }
            LH.drawLand(c, visible: vis, line: line) { _, cont in style(cont) }
            fixups(c, line) { style($0) }
        case .continent:
            let t = m.tintAlpha
            let style: (String) -> Color = { cont in
                let base = t > 0.02 ? parchment.emMix(Color(hex: LH.hex(cont)), t * 0.85) : parchment
                return self.hover == cont ? base.emMix(.white, 0.35) : base
            }
            LH.drawLand(c, visible: vis, line: line) { _, cont in style(cont) }
            fixups(c, line) { style($0) }
        default:
            LH.drawLand(c, visible: vis, line: line) { country, _ in
                self.hover == country.name ? parchment.emMix(Color(hex: Lu.gold), 0.45) : parchment
            }
        }
        // Antarctica + the Galápagos.
        let iceLit = (r.kind == .pair && r.pair.contains("Antarctica")) || r.kind == .biome
        c.fill(LH.antarctica, with: .color(Color(hex: iceLit || r.kind != .pair ? 0xf4fbff : 0xd7dde0)))
        c.stroke(LH.antarctica, with: .color(Color(hex: 0x9cc3d8)), lineWidth: line * 1.5)
        let gal = EM.galapagosPath
        c.fill(gal, with: .color(r.kind == .biome ? Color(hex: EMBiome.forest.hex) : parchment))
        c.stroke(gal, with: .color(.black.opacity(0.4)), lineWidth: line)
        if cam.scale < 2.5 {   // too small to see: a ring marks the islands
            let rr = 5 / cam.scale
            c.stroke(Path(ellipseIn: CGRect(x: EM.galapagosCentre.x - rr, y: EM.galapagosCentre.y - rr, width: rr * 2, height: rr * 2)),
                     with: .color(.white.opacity(0.7)), lineWidth: 1.2 / cam.scale)
        }

        // The glowing place ("Who lives here?").
        if let place = r.place {
            let glow = Color(hex: Lu.gold).opacity(0.55 + 0.3 * pulse)
            switch place {
            case .continent(let k):
                if k == "Antarctica" { c.fill(LH.antarctica, with: .color(glow)) }
                LH.drawLand(c, visible: vis, line: line) { _, cont in cont == k ? glow : nil }
                fixups(c, line) { $0 == k ? glow : parchment }
            case .country(let n):
                if let a = GeoAtlas.named(n) {
                    c.fill(a.path, with: .color(glow))
                    c.stroke(a.path, with: .color(Color(hex: 0x9c7b33)), lineWidth: 2 / cam.scale)
                }
                if n == "Ecuador" { c.fill(gal, with: .color(glow)) }
            }
        }

        // The true range: striped and outlined, so it reads on any tint.
        if m.reveal {
            let a = r.animal
            var range = EM.rangePath(a)
            if r.kind == .biome, let b = a.biome, !a.arctic, let region = EM.biomeRegion[b] {
                range = Path(range.cgPath.intersection(region.cgPath))
            }
            var cc = c
            cc.clip(to: range)
            cc.fill(range, with: .color(Color(hex: Lu.mint).opacity(0.75)))
            let box = range.boundingRect
            let gap = 9 / cam.scale
            var stripes = Path()
            var x = box.minX - box.height
            while x < box.maxX {
                stripes.move(to: CGPoint(x: x, y: box.maxY)); stripes.addLine(to: CGPoint(x: x + box.height, y: box.minY))
                x += gap
            }
            cc.stroke(stripes, with: .color(Color.white.opacity(0.35 + 0.35 * pulse)), lineWidth: 3 / cam.scale)
            c.stroke(range, with: .color(.white), lineWidth: 4 / cam.scale)
            c.stroke(range, with: .color(Color(hex: 0x1f6b2c)), lineWidth: 1.8 / cam.scale)
            if a.parts.contains(where: { if case .galapagos = $0 { return true }; return false }) {
                let rr = max(3, 9 / cam.scale)
                c.stroke(Path(ellipseIn: CGRect(x: EM.galapagosCentre.x - rr, y: EM.galapagosCentre.y - rr, width: rr * 2, height: rr * 2)),
                         with: .color(Color(hex: Lu.mint)), lineWidth: 3 / cam.scale)
            }
        }
    }

    /// The parts of countries that lie on another continent (Thrace, Sinai, French Guiana, Indonesian
    /// New Guinea — `LH.splitRegions`) repainted by the continent the judge gives them.
    private func fixups(_ c: GraphicsContext, _ line: CGFloat, _ style: (String) -> Color) {
        for r in LH.splitRegions {
            guard let a = GeoAtlas.named(r.country) else { continue }
            var cc = c
            cc.clip(to: r.path)
            cc.fill(a.path, with: .color(style(r.continent)))
            cc.stroke(a.path, with: .color(.black.opacity(0.28)), lineWidth: line)
        }
    }

    /// Continent names on the two choices (Gradus I) and on the glowing place.
    @ViewBuilder private func labels(_ c: EMCam) -> some View {
        let r = m.round
        if r.kind == .pair {
            ForEach(r.pair, id: \.self) { k in
                tag(k.uppercased(), hex: LH.hex(k)).position(clampIn(c.view(c.near(EM.anchor(k))), c.size))
            }
        }
        if let place = r.place, m.stage == .waiting {
            let pin: CGPoint = {
                switch place {
                case .continent(let k): return EM.anchor(k)
                case .country(let n): return GeoAtlas.named(n).map(LH.pin) ?? .zero
                }
            }()
            tag("?", hex: Lu.gold).position(clampIn(c.view(c.near(pin)), c.size))
        }
    }
    private func tag(_ s: String, hex: UInt) -> some View {
        Text(s).font(luFont(s.count > 1 ? 14 : 22, .black)).foregroundStyle(Color(hex: lhInk))
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Capsule().fill(Color.white.opacity(0.9)).overlay(Capsule().stroke(Color(hex: hex), lineWidth: 3)))
            .shadow(color: .black.opacity(0.25), radius: 3, y: 2)
            .allowsHitTesting(false)
    }
    private func clampIn(_ p: CGPoint, _ s: CGSize) -> CGPoint {
        CGPoint(x: min(max(p.x, 78), s.width - 78), y: min(max(p.y, 22), s.height - 22))
    }

    /// Animals already taken home stay on the map.
    private func stickers(_ c: EMCam) -> some View {
        ZStack {
            ForEach(Array(m.stickers.enumerated()), id: \.offset) { i, s in
                let v = c.view(c.near(s.at))
                if v.x > -20, v.x < c.size.width + 20, v.y > -20, v.y < c.size.height + 20,
                   !(i == m.stickers.count - 1 && m.stage != .waiting) {
                    EMAnimalPic(look: s.look, size: 24)
                        .background(Circle().fill(Color.white.opacity(0.7)).frame(width: 26, height: 26))
                        .position(v)
                }
            }
        }
        .allowsHitTesting(false)
    }

    /// The animal where it was dropped — then, on a miss, hopping home.
    @ViewBuilder private func landed(_ c: EMCam, _ now: Date) -> some View {
        if let a = m.dropped, m.stage != .waiting {
            let (pos, airborne): (CGPoint, Bool) = {
                if let h = m.hop {
                    let t = LH.smooth(now.timeIntervalSince(h.start) / 0.9)
                    let f = c.view(c.near(h.from)), to = c.view(c.near(h.to))
                    let lift = min(120, hypot(to.x - f.x, to.y - f.y) * 0.4)
                    return (CGPoint(x: f.x + (to.x - f.x) * t, y: f.y + (to.y - f.y) * t - lift * 4 * t * (1 - t)), t > 0 && t < 1)
                }
                return (c.view(c.near(m.dropAt ?? .zero)), false)
            }()
            let wrongSpot = m.stage == .wrong && m.hop == nil
            ZStack {
                if let at = m.dropAt, m.hop != nil {           // where it was wrongly dropped
                    Image(systemName: "xmark.circle.fill").font(.system(size: 18, weight: .bold))
                        .foregroundStyle(.white, Color(hex: Lu.coral)).position(c.view(c.near(at)))
                }
                if !(m.stage == .right || m.hop != nil || wrongSpot) {   // (a pin is drawn over the animal, below)
                    Circle().fill(Color.white)
                        .frame(width: 10, height: 10).overlay(Circle().stroke(.white, lineWidth: 2))
                        .position(pos).opacity(airborne ? 0 : 1)
                        .transition(.identity)
                }
                EMAnimalPic(look: a.look, size: 46)
                    .scaleEffect(m.stage == .right ? 1.15 : 1)
                    .rotationEffect(.degrees(wrongSpot ? -8 : 0))
                    .shadow(color: .black.opacity(0.35), radius: 3, y: 2)
                    .position(x: pos.x, y: pos.y - 24)
                // The pin: a check mark where it really lives, a cross on a wrong drop (not colour
                // alone) — drawn over the animal, so it always shows.
                if m.stage == .right || m.hop != nil || wrongSpot {
                    AnswerMark(verdict: wrongSpot ? .wrong : .right, size: 18)
                        .position(pos).opacity(airborne ? 0 : 1)
                        .transition(.identity)   // at once, as on Android (no slow fade under the per-frame clock)
                }
                if m.stage == .right {
                    Text("♥").font(.system(size: 18, weight: .black)).foregroundStyle(Color(hex: Lu.coral))
                        .position(x: pos.x + 22, y: pos.y - 52)
                }
            }
            .allowsHitTesting(false)
        }
    }

    private var legend: some View {
        // Two rows of three, so every label is readable (13 pt) on a phone.
        let all = EMBiome.allCases
        return VStack(alignment: .leading, spacing: 2) {
            ForEach([Array(all.prefix(3)), Array(all.dropFirst(3))], id: \.self) { row in
                HStack(spacing: 8) {
                    ForEach(row, id: \.self) { b in
                        HStack(spacing: 3) {
                            RoundedRectangle(cornerRadius: 3).fill(Color(hex: b.hex)).frame(width: 12, height: 12)
                                .overlay(RoundedRectangle(cornerRadius: 3).stroke(.black.opacity(0.25), lineWidth: 0.5))
                            Text(b.label).font(luFont(13, .heavy)).foregroundStyle(Color(hex: lhInk)).lineLimit(1).fixedSize()
                        }
                    }
                }
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 4)
        .background(RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.85)))
        .minimumScaleFactor(0.7)
        .padding(.horizontal, 6)
        .allowsHitTesting(false)
    }

    /// "There's more world this way" — tap to slide the map.
    private var chevrons: some View {
        HStack {
            chevron("chevron.left", -1)
            Spacer()
            chevron("chevron.right", 1)
        }
        .padding(.horizontal, 4)
    }
    private func chevron(_ icon: String, _ dir: CGFloat) -> some View {
        Button {
            let s = cam(Date())
            withAnimation(.easeInOut(duration: 0.45)) { pan.x += dir * s.size.width * 0.6 / s.scale }
            Sfx.play(.whoosh)
        } label: {
            Image(systemName: icon).font(.system(size: 18, weight: .black)).foregroundStyle(Color(hex: lhInk))
                .frame(width: 30, height: 56)
                .background(RoundedRectangle(cornerRadius: 10).fill(Color.white.opacity(0.55)))
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder private var bubble: some View {
        let good = m.stage == .right
        if let s = m.soft ?? ((m.stage == .right || m.stage == .wrong) ? m.said : nil) {
            let mark = m.soft != nil ? "" : (good || m.hop != nil ? "✓ " : "✗ ")
            Text(mark + s).font(luFont(15, .heavy)).foregroundStyle(Color(hex: lhInk))
                .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.7)
                .padding(.horizontal, 14).padding(.vertical, 8)
                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: m.soft != nil ? 0xfff7e0 : (good || m.hop != nil ? 0xdff2d4 : 0xfbe3d6)))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: m.soft != nil ? Lu.gold : (good || m.hop != nil ? Lu.mint : Lu.coral)),
                                                                        style: answerStroke(m.soft != nil || good || m.hop != nil ? nil : .wrong, width: 2))))
                .padding(.horizontal, 12).padding(.bottom, 10)
                .frame(maxHeight: .infinity, alignment: .bottom)
                .transition(.scale.combined(with: .opacity))
                .allowsHitTesting(false)
                .id(s)
        }
    }

    // MARK: The keeper's wagon

    private var wagon: some View {
        let r = m.round
        return ZStack(alignment: .bottom) {
            EMWagon()
            HStack(spacing: r.tray.count > 1 ? 6 : 0) {
                ForEach(r.tray) { a in trayAnimal(a, big: r.tray.count == 1) }
            }
            .padding(.horizontal, 14).padding(.bottom, 26)
            if r.tray.count == 1, m.stage == .waiting, dragging == nil {
                Text(m.d < 3 ? "👆 Drag me onto the map!" : "👆 Drag onto the map")
                    .font(luFont(13, .heavy)).foregroundStyle(Color(hex: lhInk))
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(Capsule().fill(Color.white.opacity(0.9)))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                    .padding(.top, 6).padding(.trailing, 14)
                    .allowsHitTesting(false)
            }
        }
        .id(m.roundID)
        .transition(.move(edge: .bottom).combined(with: .opacity))
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: m.roundID)
    }

    private func trayAnimal(_ a: EMAnimal, big: Bool) -> some View {
        let gone = (dragging == a) || (m.dropped == a && m.stage != .waiting && m.hop == nil) || (m.hop != nil && m.round.animal == a)
        return VStack(spacing: 0) {
            EMAnimalPic(look: a.look, size: big ? 78 : 56)
                .rotationEffect(.degrees(m.stage == .waiting && !LudusMotion.reduced ? (bob ? -4 : 4) : 0), anchor: .bottom)
                .animation(bob ? .easeInOut(duration: 0.8).repeatForever(autoreverses: true) : .linear(duration: 0.1), value: bob)
            if !big {
                Text(a.name).font(luFont(13, .heavy)).foregroundStyle(Color(hex: lhInk))
                    .lineLimit(2).multilineTextAlignment(.center).minimumScaleFactor(0.7)
                    .padding(.horizontal, 4).padding(.vertical, 1)
                    .background(RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0xfbf0d6)))
                    .frame(maxWidth: 84)
            }
        }
        .frame(maxWidth: big ? 120 : 88)
        .opacity(gone ? 0.15 : 1)
        .contentShape(Rectangle())
        // VoiceOver: the animal, with an action for each place it can be sent (where that's a short list).
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(a.name)
        .accessibilityHint("Drag onto the map")
        .accessibilityActions {
            ForEach(voPlaces, id: \.self) { c in
                Button("Send to \(c)") {
                    guard m.stage == .waiting, m.phase == .playing else { return }
                    let r = m.round
                    if r.kind == .reverse, let place = r.place { m.drop(a, at: m.placePin(place, for: r.animal), tol: 3) }
                    else { m.drop(a, at: m.placePin(.continent(c), for: a), tol: 3) }
                }
            }
        }
        .gesture(DragGesture(minimumDistance: 2, coordinateSpace: .named("em"))
            .onChanged { g in
                guard m.stage == .waiting, m.phase == .playing else { return }
                if dragging == nil { Sfx.play(.tick); Haptics.light() }
                dragging = a; dragPoint = g.location
                updateHover(g.location)
            }
            .onEnded { g in
                defer { dragging = nil; hover = nil; autoPan = 0 }
                guard m.stage == .waiting, mapFrame.contains(g.location) else { return }
                let c = cam(Date())
                let local = CGPoint(x: g.location.x - mapFrame.minX, y: g.location.y - mapFrame.minY)
                m.drop(a, at: c.map(local), tol: 14 / c.scale)
            })
    }

    /// The places VoiceOver offers as actions: the round's two continents, all seven, or the place
    /// a "who lives here?" tray goes to. (Country and habitat rounds are map-only.)
    private var voPlaces: [String] {
        let r = m.round
        switch r.kind {
        case .pair: return r.pair
        case .continent: return LH.continents
        case .reverse: return [EM.place(r.place?.name ?? "")]
        default: return []
        }
    }

    private func updateHover(_ loc: CGPoint) {
        guard mapFrame.contains(loc) else { hover = nil; autoPan = 0; return }
        let edge: CGFloat = 26
        autoPan = m.round.fill ? (loc.x < mapFrame.minX + edge ? -1 : (loc.x > mapFrame.maxX - edge ? 1 : 0)) : 0
        let c = cam(Date())
        let p = c.map(CGPoint(x: loc.x - mapFrame.minX, y: loc.y - mapFrame.minY))
        let h: String?
        switch m.round.kind {
        case .pair, .continent: h = EM.continent(at: p, tol: 6 / c.scale)
        case .country, .trap: h = EM.countryName(at: p, tol: 6 / c.scale)
        default: h = nil
        }
        if h != hover {
            hover = h
            if let h, m.hoverVoice { LibraryVoice.say(h) }
        }
    }

    /// The animal under the child's finger (lifted above it, with a pin where it will land).
    @ViewBuilder private var dragToken: some View {
        if let a = dragging {
            ZStack {
                Path { p in p.move(to: dragPoint); p.addLine(to: CGPoint(x: dragPoint.x, y: dragPoint.y - 30)) }
                    .stroke(Color(hex: lhInk).opacity(0.6), style: StrokeStyle(lineWidth: 2, dash: [3, 3]))
                Circle().stroke(Color(hex: lhInk), lineWidth: 2.5).background(Circle().fill(Color.white.opacity(0.5)))
                    .frame(width: 16, height: 16).position(dragPoint)
                EMAnimalPic(look: a.look, size: 64)
                    .shadow(color: .black.opacity(0.35), radius: 5, y: 4)
                    .position(x: dragPoint.x, y: dragPoint.y - 58)
            }
            .allowsHitTesting(false)
        }
    }
}

/// Biome glyph points (a sparse grid over the land), for texture on the habitat map.
@MainActor
enum EMGlyphs {
    static let all: [(CGPoint, EMBiome, Int, Int)] = {
        var out: [(CGPoint, EMBiome, Int, Int)] = []
        var y: CGFloat = 70, row = 0
        while y < LH.iceTop - 6 {
            var x: CGFloat = row % 2 == 0 ? 4 : 15, col = 0
            while x < 1000 {
                let p = CGPoint(x: x, y: y)
                if LH.country(at: p) != nil {
                    let b = EM.biome(at: p)
                    out.append((p, b, row, col))
                }
                x += 22; col += 1
            }
            y += 19; row += 1
        }
        return out
    }()
}

// MARK: - Scene

/// The keeper's wagon: a wooden cage cart with its door swung open.
private struct EMWagon: View {
    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height
            let bed = CGRect(x: 8, y: h - 34, width: w - 16, height: 16)
            // wheels
            for x in [w * 0.18, w * 0.82] {
                let r: CGFloat = 17
                let c = CGRect(x: x - r, y: h - r * 2 - 1, width: r * 2, height: r * 2)
                ctx.fill(Path(ellipseIn: c), with: .color(Color(hex: 0x5a3a1e)))
                ctx.stroke(Path(ellipseIn: c.insetBy(dx: 4, dy: 4)), with: .color(Color(hex: 0xc79a58)), lineWidth: 3)
                for k in 0..<6 {
                    let a = Double(k) / 6 * .pi
                    var p = Path(); p.move(to: CGPoint(x: x - CGFloat(cos(a)) * 12, y: c.midY - CGFloat(sin(a)) * 12))
                    p.addLine(to: CGPoint(x: x + CGFloat(cos(a)) * 12, y: c.midY + CGFloat(sin(a)) * 12))
                    ctx.stroke(p, with: .color(Color(hex: 0xc79a58)), lineWidth: 2)
                }
            }
            // back wall + floor
            ctx.fill(Path(roundedRect: CGRect(x: 14, y: 10, width: w - 28, height: h - 40), cornerRadius: 10),
                     with: .linearGradient(Gradient(colors: [Color(hex: 0x8a5a2e).opacity(0.55), Color(hex: 0x6b4423).opacity(0.75)]),
                                           startPoint: CGPoint(x: 0, y: 10), endPoint: CGPoint(x: 0, y: h - 30)))
            ctx.fill(Path(roundedRect: bed, cornerRadius: 4), with: .color(Color(hex: 0x7b4f28)))
            ctx.stroke(Path(roundedRect: bed, cornerRadius: 4), with: .color(Color(hex: 0x4a2e14)), lineWidth: 2)
            // straw
            for i in 0..<Int(w / 7) {
                var p = Path()
                let x = 16 + CGFloat(i) * 7
                p.move(to: CGPoint(x: x, y: bed.minY + 1)); p.addLine(to: CGPoint(x: x + CGFloat((i * 37) % 9) - 4, y: bed.minY - 6))
                ctx.stroke(p, with: .color(Color(hex: 0xe8c769)), lineWidth: 1.5)
            }
            // roof beam
            ctx.fill(Path(roundedRect: CGRect(x: 6, y: 4, width: w - 12, height: 12), cornerRadius: 5), with: .color(Color(hex: 0x7b4f28)))
            // bars on the left and right ends only (the middle is the open door)
            for i in 0..<3 {
                for side in [CGFloat(22), w - 22] {
                    let x = side + (side < w / 2 ? CGFloat(i) : -CGFloat(i)) * 12
                    ctx.fill(Path(roundedRect: CGRect(x: x - 2.5, y: 14, width: 5, height: bed.minY - 14), cornerRadius: 2.5), with: .color(Color(hex: 0x3b3b42)))
                }
            }
            // the open door, swung out
            var door = Path()
            door.addRoundedRect(in: CGRect(x: w - 30, y: 18, width: 22, height: bed.minY - 22), cornerSize: CGSize(width: 3, height: 3))
            ctx.stroke(door, with: .color(Color(hex: 0x3b3b42)), lineWidth: 3)
        }
        .allowsHitTesting(false)
    }
}

/// The menagerie courtyard: a warm Roman sky, an arcade of stone arches, sand underfoot, paw prints.
/// Drawn once; the drifting clouds are Core Animation sprites (no per-frame work).
private struct EMBackdrop: View {
    var paused = false
    private static let cloud = AmbientArt(CGSize(width: 124, height: 46)) { ctx, size in
        let ox = size.width / 2 - 29, oy = size.height / 2      // the puff group's anchor
        for (dx, r) in [(0.0, 26.0), (28, 34), (60, 24)] {
            ctx.fill(Path(ellipseIn: CGRect(x: ox + dx - r, y: oy - r * 0.6, width: r * 2, height: r * 1.2)), with: .color(.white.opacity(0.75)))
        }
    }
    var body: some View {
        ZStack {
            Canvas { ctx, size in
                ctx.fill(Path(CGRect(origin: .zero, size: size)),
                         with: .linearGradient(Gradient(colors: [Color(hex: 0x86c6e6), Color(hex: 0xcde7ee), Color(hex: 0xf6dcae)]),
                                               startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height * 0.62)))
            }
            // drifting clouds
            AmbientLayer(fps: 20, paused: paused) { size in
                let w = size.width, h = size.height
                return (0..<3).map { i in
                    let v = Double(6 + i * 3), span = Double(w) + 260
                    return AmbientSprite(art: Self.cloud, center: CGPoint(x: 0, y: h * [0.08, 0.2, 0.33][i]), tracks: [
                        AmbientTrack(keyPath: "position.x", period: span / v) { t in
                            (t * v + Double(i) * 220).truncatingRemainder(dividingBy: span) - 130 + 29
                        }])
                }
            }
            Canvas { ctx, size in
                let w = size.width, h = size.height
                // the arcade
                let top = h * 0.5, arch: CGFloat = 64
                ctx.fill(Path(CGRect(x: 0, y: top - 30, width: w, height: h * 0.22)), with: .color(Color(hex: 0xe2c9a0)))
                var x: CGFloat = -arch / 2
                while x < w + arch {
                    var p = Path()
                    p.move(to: CGPoint(x: x + 12, y: top + h * 0.18))
                    p.addLine(to: CGPoint(x: x + 12, y: top + 10))
                    p.addArc(center: CGPoint(x: x + arch / 2, y: top + 10), radius: arch / 2 - 12, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
                    p.addLine(to: CGPoint(x: x + arch - 12, y: top + h * 0.18)); p.closeSubpath()
                    ctx.fill(p, with: .color(Color(hex: 0x9a7d58).opacity(0.55)))
                    x += arch
                }
                ctx.fill(Path(CGRect(x: 0, y: top - 36, width: w, height: 8)), with: .color(Color(hex: 0xc4a77c)))
                // sand
                let ground = top + h * 0.18
                ctx.fill(Path(CGRect(x: 0, y: ground, width: w, height: h - ground)),
                         with: .linearGradient(Gradient(colors: [Color(hex: 0xe8cf9c), Color(hex: 0xd4b47a)]), startPoint: CGPoint(x: 0, y: ground), endPoint: CGPoint(x: 0, y: h)))
                // a trail of paw prints, heading out of the gate
                for i in 0..<9 {
                    let px = w * 0.1 + CGFloat(i) * w * 0.1, py = ground + 30 + CGFloat(i % 2) * 14 + CGFloat(i) * 6
                    ctx.fill(Path(ellipseIn: CGRect(x: px, y: py, width: 9, height: 8)), with: .color(Color(hex: 0xb8975e).opacity(0.6)))
                    for k in 0..<3 {
                        ctx.fill(Path(ellipseIn: CGRect(x: px - 3 + CGFloat(k) * 5, y: py - 5, width: 4, height: 4)), with: .color(Color(hex: 0xb8975e).opacity(0.6)))
                    }
                }
            }
        }
    }
}

private extension Color {
    /// Blend toward another colour by t (0…1) — sRGB components.
    func emMix(_ o: Color, _ t: Double) -> Color {
        let a = UIColor(self), b = UIColor(o)
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        a.getRed(&r1, green: &g1, blue: &b1, alpha: &a1); b.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        let k = CGFloat(t)
        return Color(red: Double(r1 + (r2 - r1) * k), green: Double(g1 + (g2 - g1) * k), blue: Double(b1 + (b2 - b1) * k))
    }
}
