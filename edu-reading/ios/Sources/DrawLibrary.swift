import SwiftUI

// The Draw studio's pictures. A picture is built in PARTS, in the order a child
// would draw it: the snowman's body, then his head, his eyes, his buttons, his
// arms. Each part is traced (or tapped, for a dot) and the child's own line stays
// as the drawing — nothing is ever pasted over it. Closed parts can then be
// coloured in, stickers added, and the finished picture comes alive.
//
// Paths use the stroke language in Strokes.swift, on a 0–1 square, y DOWN. The
// order of pictures follows pre-writing development: lines down and across first,
// then circles, then circles with lines, then corners and diagonals.
//
// A part can also be GIVEN — drawn already, in pale ink — so the earliest pictures
// can be rich (a cloud to rain from) while the child only does the easy strokes.

struct DrawPart {
    enum Kind { case trace, dot, given, free }
    let kind: Kind
    let path: String
    /// A closed shape: it can be coloured in by tapping inside it.
    var closed = false
    /// What the finished picture uses for this part in the "goal" thumbnail.
    var fill: UInt? = nil
    /// The line colour of this part in the goal thumbnail (and its default ink).
    var ink: UInt? = nil
    /// The part moves when the picture comes alive (arms wave, wings flap).
    var wiggle: Wiggle? = nil
    /// A FREE part: drawn any way the child likes inside this area (the cat's tail,
    /// grass). `path` is then only the sample shown in the finished example.
    var area: CGRect? = nil
    /// What to say when this part comes up (free parts ask for it in words).
    var say: String? = nil

    struct Wiggle { let anchor: CGPoint; let degrees: Double; var speed: Double = 2.2 }

    static func trace(_ p: String, closed: Bool = false, fill: UInt? = nil, ink: UInt? = nil,
                      wiggle: Wiggle? = nil) -> DrawPart {
        DrawPart(kind: .trace, path: p, closed: closed, fill: fill, ink: ink, wiggle: wiggle)
    }
    static func free(_ area: CGRect, sample: String, ink: UInt? = nil, say: String) -> DrawPart {
        DrawPart(kind: .free, path: sample, ink: ink, area: area, say: say)
    }
    static func dot(_ x: Double, _ y: Double) -> DrawPart { DrawPart(kind: .dot, path: "D \(x) \(y)") }
    static func given(_ p: String, closed: Bool = false, fill: UInt? = nil) -> DrawPart {
        DrawPart(kind: .given, path: p, closed: closed, fill: fill)
    }
}

/// A sticker the picture offers, and (optionally) where it belongs — the hat goes
/// on the snowman's head, not wherever the finger lets go.
struct DrawSticker: Hashable {
    let emoji: String
    var at: CGPoint? = nil
    var size: CGFloat = 0.16
}

/// How the finished picture moves.
enum DrawMotion { case bob, bounce, float, sway, drive, swim, rock, pulse, crawl, launch, still }
enum DrawParticles { case none, rain, snow, bubbles, sparkles, hearts, leaves, smoke(CGPoint), stars }

/// Where a finished picture lives: a sky and a ground behind the child's drawing.
enum DrawScene {
    case meadow, sky, snow, sea, water, night, road, rainy, pond, beach

    /// Top and bottom of the sky, then the ground colour and how much of the square it takes.
    var look: (top: UInt, bottom: UInt, ground: UInt?, groundHeight: CGFloat) {
        switch self {
        case .meadow: return (0xBFE3F7, 0xE8F5FC, 0x9CCB72, 0.16)
        case .sky: return (0xA9D8F5, 0xEAF6FD, nil, 0)
        case .snow: return (0xC9DDF0, 0xEEF4FA, 0xFFFFFF, 0.2)
        case .sea: return (0xBFE3F7, 0xE8F5FC, 0x5DA9DC, 0.2)
        case .water: return (0x8FCBEB, 0x4E9FD0, nil, 0)
        case .night: return (0x5B6FB0, 0x95A3D8, nil, 0)
        case .road: return (0xBFE3F7, 0xE8F5FC, 0x9AA3AB, 0.16)
        case .rainy: return (0xB7C4CF, 0xE3E9EE, 0x9CCB72, 0.12)
        case .pond: return (0xBFE3F7, 0xE8F5FC, 0x6FB3C9, 0.24)
        case .beach: return (0xA9D8F5, 0xEAF6FD, 0xF2D9A0, 0.18)
        }
    }
}

struct DrawPicture: Identifiable {
    let name: String           // spoken, and shown as a word at the end
    let parts: [DrawPart]
    var stickers: [DrawSticker] = []
    var motion: DrawMotion = .bob
    var particles: DrawParticles = .sparkles
    var id: String { name }

    /// The scene it comes alive in.
    var scene: DrawScene {
        switch name {
        case "rain", "umbrella": return .rainy
        case "snowman": return .snow
        case "boat": return .sea
        case "fish": return .water
        case "frog": return .pond
        case "car": return .road
        case "rocket", "moon", "star": return .night
        case "ice cream": return .beach
        case "ball", "balloon", "kite", "sun", "rainbow", "apple": return .sky
        default: return .meadow
        }
    }

    /// Parsed strokes for each part — parsed once per picture, not on every frame and touch.
    var strokes: [[Strokes.Stroke]] {
        if let c = DrawPicture.cache[name] { return c }
        let v = parts.map { Strokes.parse($0.path) }
        DrawPicture.cache[name] = v
        return v
    }
    private static var cache: [String: [[Strokes.Stroke]]] = [:]
    var traceable: [Int] { parts.indices.filter { parts[$0].kind != .given } }
}

enum Crayon {
    static let colours: [UInt] = [0xE5483B, 0xF28C28, 0xF6C945, 0x4CAF50, 0x3B8ED0,
                                  0x8E5BBE, 0xF28DB2, 0x8B5A2B, 0x2E2E2E]
    static let ink: UInt = 0x3B4A5A
}

enum DrawLibrary {
    private static let red: UInt = 0xE5483B, orange: UInt = 0xF28C28, yellow: UInt = 0xF6C945
    private static let green: UInt = 0x4CAF50, blue: UInt = 0x3B8ED0, purple: UInt = 0x8E5BBE
    private static let pink: UInt = 0xF28DB2, brown: UInt = 0x8B5A2B, black: UInt = 0x2E2E2E
    private static let grey: UInt = 0xB8C2CC, white: UInt = 0xFFFFFF, sky: UInt = 0x9FD3F0

    static func find(_ name: String) -> DrawPicture? { all.first { $0.name == name } }

    static let all: [DrawPicture] = [
        // ── Lines down ─────────────────────────────────────────────
        DrawPicture(name: "rain", parts: [
            .given("A .3 .3 .13 160 290 A .5 .22 .16 215 325 A .7 .3 .13 250 380 L .8 .42 L .2 .42",
                   closed: true, fill: grey),
            .trace("M .28 .5 L .28 .66", ink: blue),
            .trace("M .44 .5 L .44 .72", ink: blue),
            .trace("M .6 .5 L .6 .66", ink: blue),
            .trace("M .76 .5 L .76 .72", ink: blue),
        ], stickers: [DrawSticker(emoji: "☂️"), DrawSticker(emoji: "🐸"), DrawSticker(emoji: "🌈")],
        motion: .bob, particles: .rain),

        DrawPicture(name: "fence", parts: [
            .given("M .04 .86 L .96 .86", ink_: green),
            .trace("M .16 .3 L .16 .86", ink: brown),
            .trace("M .39 .3 L .39 .86", ink: brown),
            .trace("M .62 .3 L .62 .86", ink: brown),
            .trace("M .85 .3 L .85 .86", ink: brown),
            .trace("M .1 .46 L .91 .46", ink: brown),
            .trace("M .1 .68 L .91 .68", ink: brown),
        ], stickers: [DrawSticker(emoji: "🌻"), DrawSticker(emoji: "🐦"), DrawSticker(emoji: "🐌")],
        motion: .still, particles: .leaves),

        // ── Circles ────────────────────────────────────────────────
        DrawPicture(name: "ball", parts: [
            .trace("A .5 .52 .32 -90 -450", closed: true, fill: red),
            .trace("A .12 .52 .3 -50 50"),
        ], stickers: [DrawSticker(emoji: "🐶"), DrawSticker(emoji: "⭐️")], motion: .bounce, particles: .sparkles),

        DrawPicture(name: "sun", parts: [
            .trace("A .5 .5 .2 -90 -450", closed: true, fill: yellow),
            .trace("M .5 .2 L .5 .05", ink: orange),
            .trace("M .5 .8 L .5 .95", ink: orange),
            .trace("M .2 .5 L .05 .5", ink: orange),
            .trace("M .8 .5 L .95 .5", ink: orange),
            .dot(0.43, 0.46), .dot(0.57, 0.46),
            .trace("A .5 .53 .08 20 160"),
        ], stickers: [DrawSticker(emoji: "🕶️", at: CGPoint(x: 0.5, y: 0.47), size: 0.2), DrawSticker(emoji: "☁️")],
        motion: .pulse, particles: .sparkles),

        DrawPicture(name: "balloon", parts: [
            .trace("E .5 .36 .24 .29 -90 -450", closed: true, fill: red),
            .trace("M .5 .65 L .45 .74 L .55 .84 L .5 .95"),
        ], stickers: [DrawSticker(emoji: "🎀", at: CGPoint(x: 0.5, y: 0.66), size: 0.1), DrawSticker(emoji: "🐻")],
        motion: .float, particles: .hearts),

        DrawPicture(name: "apple", parts: [
            .trace("A .5 .58 .3 -90 -450", closed: true, fill: red),
            .trace("M .5 .28 L .52 .12", ink: brown),
            .trace("E .65 .19 .1 .05 180 -180", closed: true, fill: green),
        ], stickers: [DrawSticker(emoji: "🐛", at: CGPoint(x: 0.62, y: 0.62), size: 0.13)], motion: .rock, particles: .sparkles),

        DrawPicture(name: "snowman", parts: [
            .trace("A .5 .68 .24 90 -270", closed: true, fill: white),
            .trace("A .5 .3 .15 -90 -450", closed: true, fill: white),
            .dot(0.45, 0.27), .dot(0.55, 0.27),
            .dot(0.5, 0.6), .dot(0.5, 0.7), .dot(0.5, 0.8),
            .trace("M .29 .58 L .1 .44", ink: brown,
                   wiggle: .init(anchor: CGPoint(x: 0.29, y: 0.58), degrees: 16, speed: 3)),
            .trace("M .71 .58 L .9 .44", ink: brown,
                   wiggle: .init(anchor: CGPoint(x: 0.71, y: 0.58), degrees: -16, speed: 3)),
        ], stickers: [DrawSticker(emoji: "🎩", at: CGPoint(x: 0.5, y: 0.12), size: 0.2),
                      DrawSticker(emoji: "🧣", at: CGPoint(x: 0.5, y: 0.47), size: 0.15),
                      DrawSticker(emoji: "🥕", at: CGPoint(x: 0.54, y: 0.31), size: 0.1)],
        motion: .still, particles: .snow),

        DrawPicture(name: "flower", parts: [
            .trace("A .5 .32 .07 -90 -450", closed: true, fill: yellow),
            .trace("A .5 .14 .1 -90 -450", closed: true, fill: pink),
            .trace("A .32 .32 .1 180 -180", closed: true, fill: pink),
            .trace("A .68 .32 .1 0 -360", closed: true, fill: pink),
            .trace("M .5 .39 L .5 .95", ink: green),
            .trace("E .62 .78 .11 .05 180 -180", closed: true, fill: green),
        ], stickers: [DrawSticker(emoji: "🐝"), DrawSticker(emoji: "🦋")], motion: .sway, particles: .sparkles),

        // ── Circles with lines, more parts ─────────────────────────
        DrawPicture(name: "tree", parts: [
            .trace("A .5 .33 .26 -90 -450", closed: true, fill: green),
            .trace("M .44 .57 L .44 .95 L .56 .95 L .56 .57", closed: true, fill: brown),
            .dot(0.38, 0.3), .dot(0.6, 0.24), .dot(0.55, 0.43),
            .free(CGRect(x: 0.04, y: 0.86, width: 0.92, height: 0.12), sample: "W .08 .93 .92 .025 7",
                  ink: 0x4CAF50, say: "Now draw some grass!"),
        ], stickers: [DrawSticker(emoji: "🐿️"), DrawSticker(emoji: "🦉"), DrawSticker(emoji: "🍎")],
        motion: .sway, particles: .leaves),

        DrawPicture(name: "fish", parts: [
            .trace("E .44 .5 .3 .2 -90 -450", closed: true, fill: orange),
            .trace("M .73 .5 L .94 .32 L .94 .68 L .73 .5", closed: true, fill: orange),
            .dot(0.27, 0.45),
            .trace("A .36 .52 .06 -40 40"),
        ], stickers: [DrawSticker(emoji: "🫧"), DrawSticker(emoji: "🐚")], motion: .swim, particles: .bubbles),

        DrawPicture(name: "cat", parts: [
            .trace("A .5 .58 .3 -90 -450", closed: true, fill: orange),
            .trace("M .26 .42 L .25 .12 L .45 .3", closed: true, fill: orange),
            .trace("M .55 .3 L .75 .12 L .74 .42", closed: true, fill: orange),
            .dot(0.4, 0.54), .dot(0.6, 0.54),
            .dot(0.5, 0.64),
            .trace("M .36 .66 L .1 .62", wiggle: .init(anchor: CGPoint(x: 0.36, y: 0.66), degrees: 8)),
            .trace("M .64 .66 L .9 .62", wiggle: .init(anchor: CGPoint(x: 0.64, y: 0.66), degrees: -8)),
            .free(CGRect(x: 0.74, y: 0.62, width: 0.24, height: 0.34), sample: "M .76 .86 A .84 .74 .12 120 -60",
                  ink: 0xF28C28, say: "Now give the cat a tail — any way you like!"),
        ], stickers: [DrawSticker(emoji: "🎀", at: CGPoint(x: 0.7, y: 0.33), size: 0.12), DrawSticker(emoji: "🐟")],
        motion: .rock, particles: .hearts),

        DrawPicture(name: "snail", parts: [
            .trace("A .55 .5 .25 -90 -450", closed: true, fill: orange),
            .trace("S .55 .5 .16 1.25", ink: brown),
            .trace("M .88 .8 L .1 .8", ink: green),
            .trace("M .14 .8 L .1 .55", ink: green),
            .dot(0.1, 0.52),
            .free(CGRect(x: 0.06, y: 0.84, width: 0.88, height: 0.13), sample: "W .3 .9 .95 .015 3",
                  ink: 0x8FC1E3, say: "Snails leave a shiny trail. Draw one!"),
        ], stickers: [DrawSticker(emoji: "🍄"), DrawSticker(emoji: "🌿")], motion: .crawl, particles: .leaves),

        DrawPicture(name: "ladybug", parts: [
            .trace("A .5 .56 .3 -90 -450", closed: true, fill: red),
            .trace("A .5 .24 .12 180 360 L .38 .24", closed: true, fill: black),
            .trace("M .5 .26 L .5 .86", ink: black),
            .dot(0.37, 0.45), .dot(0.63, 0.45), .dot(0.38, 0.68), .dot(0.62, 0.68),
        ], stickers: [DrawSticker(emoji: "🍃"), DrawSticker(emoji: "🌼")], motion: .crawl, particles: .sparkles),

        DrawPicture(name: "frog", parts: [
            .trace("E .5 .62 .32 .24 -90 -450", closed: true, fill: green),
            .trace("A .34 .38 .1 -90 -450", closed: true, fill: white),
            .trace("A .66 .38 .1 -90 -450", closed: true, fill: white),
            .dot(0.34, 0.39), .dot(0.66, 0.39),
            .trace("A .5 .6 .15 20 160"),
        ], stickers: [DrawSticker(emoji: "👑", at: CGPoint(x: 0.5, y: 0.22), size: 0.13), DrawSticker(emoji: "🪷"), DrawSticker(emoji: "🪰")],
        motion: .bounce, particles: .bubbles),

        // ── Corners and diagonals ──────────────────────────────────
        DrawPicture(name: "kite", parts: [
            .trace("M .5 .05 L .78 .38 L .5 .72 L .22 .38 L .5 .05", closed: true, fill: purple),
            .trace("M .5 .05 L .5 .72", ink: brown),
            .trace("M .22 .38 L .78 .38", ink: brown),
            .trace("M .5 .72 L .42 .8 L .56 .87 L .46 .95", ink: red),
        ], stickers: [DrawSticker(emoji: "🎀"), DrawSticker(emoji: "☁️"), DrawSticker(emoji: "🐦")],
        motion: .float, particles: .leaves),

        DrawPicture(name: "house", parts: [
            .trace("M .2 .45 L .2 .92 L .8 .92 L .8 .45 L .2 .45", closed: true, fill: yellow),
            .trace("M .12 .47 L .5 .12 L .88 .47", closed: true, fill: red),
            .trace("M .42 .92 L .42 .68 L .58 .68 L .58 .92", closed: true, fill: brown),
            .trace("M .66 .27 L .66 .14 L .76 .14 L .76 .36", ink: red),
            .given("M .25 .54 L .38 .54 L .38 .67 L .25 .67 L .25 .54", closed: true, fill: sky),
            .given("M .62 .54 L .75 .54 L .75 .67 L .62 .67 L .62 .54", closed: true, fill: sky),
        ], stickers: [DrawSticker(emoji: "🐈", at: CGPoint(x: 0.3, y: 0.86), size: 0.12), DrawSticker(emoji: "🌷"), DrawSticker(emoji: "☀️")],
        motion: .still, particles: .smoke(CGPoint(x: 0.71, y: 0.12))),

        DrawPicture(name: "car", parts: [
            .trace("M .08 .68 L .08 .48 L .28 .48 L .38 .28 L .66 .28 L .76 .48 L .92 .48 L .92 .68 L .08 .68",
                   closed: true, fill: blue),
            .trace("M .41 .33 L .63 .33 L .7 .46 L .34 .46 L .41 .33", closed: true, fill: sky),
            .trace("A .28 .72 .1 90 -270", closed: true, fill: black),
            .trace("A .72 .72 .1 90 -270", closed: true, fill: black),
        ], stickers: [DrawSticker(emoji: "🐶", at: CGPoint(x: 0.5, y: 0.38), size: 0.12), DrawSticker(emoji: "💨")],
        motion: .drive, particles: .none),

        DrawPicture(name: "boat", parts: [
            .trace("M .1 .62 L .9 .62 L .76 .82 L .24 .82 L .1 .62", closed: true, fill: red),
            .trace("M .5 .62 L .5 .1", ink: brown),
            .trace("M .52 .14 L .82 .55 L .52 .55", closed: true, fill: white),
            .trace("W .05 .9 .95 .03 3", ink: blue),
        ], stickers: [DrawSticker(emoji: "🐳"), DrawSticker(emoji: "🚩", at: CGPoint(x: 0.53, y: 0.07), size: 0.1)],
        motion: .rock, particles: .none),

        DrawPicture(name: "ice cream", parts: [
            .trace("A .5 .38 .22 -180 0 L .28 .38", closed: true, fill: pink),
            .trace("M .3 .42 L .5 .94 L .7 .42", closed: true, fill: 0xE0B070),
            .dot(0.5, 0.12),
        ], stickers: [DrawSticker(emoji: "🍒", at: CGPoint(x: 0.5, y: 0.12), size: 0.12), DrawSticker(emoji: "🍫")],
        motion: .rock, particles: .sparkles),

        DrawPicture(name: "umbrella", parts: [
            .trace("A .5 .48 .38 180 360 L .12 .48", closed: true, fill: purple),
            .trace("M .5 .48 L .5 .82 A .42 .82 .08 0 180", ink: black),
        ], stickers: [DrawSticker(emoji: "🦆"), DrawSticker(emoji: "💧")], motion: .sway, particles: .rain),

        DrawPicture(name: "rainbow", parts: [
            .trace("A .5 .78 .42 180 360", ink: red),
            .trace("A .5 .78 .3 180 360", ink: yellow),
            .trace("A .5 .78 .18 180 360", ink: blue),
            .given("A .14 .8 .09 180 330 A .3 .8 .09 210 360 L .05 .8", closed: true, fill: white),
            .given("A .7 .8 .09 180 330 A .86 .8 .09 210 360 L .61 .8", closed: true, fill: white),
        ], stickers: [DrawSticker(emoji: "🦄"), DrawSticker(emoji: "☀️")], motion: .still, particles: .sparkles),

        DrawPicture(name: "butterfly", parts: [
            .trace("M .5 .25 L .5 .8", ink: black),
            .trace("A .32 .38 .16 -90 -450", closed: true, fill: purple,
                   wiggle: .init(anchor: CGPoint(x: 0.5, y: 0.45), degrees: 0, speed: 5)),
            .trace("A .68 .38 .16 -90 -450", closed: true, fill: purple,
                   wiggle: .init(anchor: CGPoint(x: 0.5, y: 0.45), degrees: 0, speed: 5)),
            .trace("A .36 .66 .11 -90 -450", closed: true, fill: pink,
                   wiggle: .init(anchor: CGPoint(x: 0.5, y: 0.55), degrees: 0, speed: 5)),
            .trace("A .64 .66 .11 -90 -450", closed: true, fill: pink,
                   wiggle: .init(anchor: CGPoint(x: 0.5, y: 0.55), degrees: 0, speed: 5)),
            .trace("M .48 .25 L .4 .1", ink: black),
            .trace("M .52 .25 L .6 .1", ink: black),
        ], stickers: [DrawSticker(emoji: "🌸"), DrawSticker(emoji: "🌼")], motion: .float, particles: .sparkles),

        DrawPicture(name: "rocket", parts: [
            .trace("M .5 .06 L .64 .26 L .64 .7 L .36 .7 L .36 .26 L .5 .06", closed: true, fill: white),
            .trace("A .5 .38 .07 -90 -450", closed: true, fill: sky),
            .trace("M .36 .5 L .22 .74 L .36 .7", closed: true, fill: red),
            .trace("M .64 .5 L .78 .74 L .64 .7", closed: true, fill: red),
            .trace("M .4 .72 L .5 .94 L .6 .72", closed: true, fill: orange),
        ], stickers: [DrawSticker(emoji: "👩‍🚀", at: CGPoint(x: 0.5, y: 0.38), size: 0.1), DrawSticker(emoji: "🪐"), DrawSticker(emoji: "⭐️")],
        motion: .launch, particles: .stars),

        DrawPicture(name: "moon", parts: [
            .trace("A .5 .5 .36 -60 -300 A .78 .5 .33 107 253", closed: true, fill: yellow),
            .dot(0.8, 0.2), .dot(0.86, 0.72),
        ], stickers: [DrawSticker(emoji: "🦉"), DrawSticker(emoji: "☁️")], motion: .bob, particles: .stars),

        DrawPicture(name: "star", parts: [
            .trace("M .5 .07 L .62 .38 L .94 .38 L .68 .58 L .78 .9 L .5 .7 L .22 .9 L .32 .58 L .06 .38 L .38 .38 L .5 .07",
                   closed: true, fill: yellow),
            .dot(0.43, 0.5), .dot(0.57, 0.5),
        ], stickers: [DrawSticker(emoji: "✨")], motion: .pulse, particles: .stars),
    ]
}

private extension DrawPart {
    /// A given (pre-drawn) line with a colour, for ground lines and the like.
    static func given(_ p: String, ink_: UInt) -> DrawPart {
        DrawPart(kind: .given, path: p, closed: false, fill: nil, ink: ink_)
    }
}
