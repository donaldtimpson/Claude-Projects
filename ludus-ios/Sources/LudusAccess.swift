import SwiftUI
import UIKit

// MARK: - Access: one place for the arcade's accessibility switches
//
//   • `LudusMotion.reduced` — iOS Reduce Motion (or DEBUG `LUDUS_REDUCE_MOTION=1`). Every shake,
//     burst, confetti and zoom asks it: shakes stand still (the shell's coral miss glow is the
//     cue), bursts and confetti become a short fade in place, the map's zoom becomes a crossfade.
//     A plain static read, so GeometryEffects and models can ask it too (no environment needed).
//   • `AnswerMark` / `.answerMark(_:)` — right and wrong are never colour alone: a ✓ or ✗ badge
//     rides on whatever turned mint or coral (and a wrong tile's border can go dashed).
//   • `LudusPace` — "Relaxed timing", a per-player switch in the Tabularium: every timed game
//     stretches its spawns, falls, walks and clocks by `ArcadeModel.timeScale` / `paced(_:)` (1.5×).

enum LudusMotion {
    /// Reduce Motion is on: no shakes, no flying particles, no zooms.
    static var reduced: Bool {
        #if DEBUG
        if debugReduced { return true }
        #endif
        return UIAccessibility.isReduceMotionEnabled
    }
    #if DEBUG
    private static let debugReduced = ProcessInfo.processInfo.environment["LUDUS_REDUCE_MOTION"] != nil
    #endif

    /// `a`, or a short plain fade under Reduce Motion (for springs, bounces and zooms).
    static func anim(_ a: Animation) -> Animation { reduced ? .easeInOut(duration: 0.2) : a }

    /// A side-to-side offset `x` (a shake), or nothing under Reduce Motion.
    static func shake(_ x: CGFloat) -> CGFloat { reduced ? 0 : x }
}

extension View {
    /// A transition that is `t` normally and a plain fade under Reduce Motion.
    func motionSafeTransition(_ t: AnyTransition) -> some View {
        transition(LudusMotion.reduced ? .opacity : t)
    }
}

/// Under Reduce Motion a shake becomes this: the view dims for a moment and comes back (no movement).
/// `t` runs 0 → 1 as the shake would (0 and 1 = untouched).
struct ReducedShakeFade: ViewModifier, Animatable {
    var t: CGFloat
    var animatableData: CGFloat {
        get { t }
        set { t = newValue }
    }
    func body(content: Content) -> some View {
        let k = (t > 0 && t < 1) ? sin(t * .pi) : 0
        return content.opacity(1 - 0.45 * k)
    }
}

// MARK: Right / wrong marks

enum AnswerVerdict: Equatable {
    case right, wrong

    var symbol: String { self == .right ? "checkmark" : "xmark" }
    /// Deeper than `Lu.mint` / `Lu.coral`, so the white glyph reads on it and on light tiles.
    var fill: UInt { self == .right ? 0x2f8a45 : 0xc23f2a }
    var spoken: String { self == .right ? "Right" : "Wrong" }

    /// .right for the right answer, .wrong for a wrong pick, nil otherwise.
    static func of(right: Bool, wrong: Bool) -> AnswerVerdict? { right ? .right : (wrong ? .wrong : nil) }
}

/// A ✓ / ✗ badge: a white-rimmed disc with a heavy glyph. Shape, not colour, tells them apart.
struct AnswerMark: View {
    let verdict: AnswerVerdict
    var size: CGFloat = 24
    var body: some View {
        ZStack {
            Circle().fill(Color.white)
            Circle().fill(Color(hex: verdict.fill)).padding(size * 0.09)
            Image(systemName: verdict.symbol)
                .font(.system(size: size * 0.5, weight: .black))
                .foregroundStyle(.white)
        }
        .frame(width: size, height: size)
        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
        .allowsHitTesting(false)
        .accessibilityLabel(verdict.spoken)
    }
}

extension View {
    /// Pins a ✓ / ✗ badge on this view's corner while `verdict` is set (nil = nothing).
    func answerMark(_ verdict: AnswerVerdict?, size: CGFloat = 24, alignment: Alignment = .topTrailing,
                    inset: CGFloat = 6) -> some View {
        overlay(alignment: alignment) {
            if let verdict {
                let dx: CGFloat = alignment.horizontal == .leading ? -inset : (alignment.horizontal == .trailing ? inset : 0)
                let dy: CGFloat = alignment.vertical == .top ? -inset : (alignment.vertical == .bottom ? inset : 0)
                AnswerMark(verdict: verdict, size: size)
                    .offset(x: dx, y: dy)
                    .transition(.opacity)
            }
        }
    }

    /// Shorthand: ✓ when `right`, ✗ when `wrong`.
    func answerMark(right: Bool, wrong: Bool, size: CGFloat = 24, alignment: Alignment = .topTrailing,
                    inset: CGFloat = 6) -> some View {
        answerMark(AnswerVerdict.of(right: right, wrong: wrong), size: size, alignment: alignment, inset: inset)
    }
}

/// A wrong pick's outline is dashed, a right one's solid — a second non-colour cue for tiles whose
/// badge corner is crowded. Use as the stroke style of the tile's border.
func answerStroke(_ verdict: AnswerVerdict?, width: CGFloat) -> StrokeStyle {
    verdict == .wrong ? StrokeStyle(lineWidth: width, lineCap: .round, dash: [width * 2.2, width * 1.6])
                      : StrokeStyle(lineWidth: width)
}

// MARK: Relaxed timing

/// "Relaxed timing" (Tabularium, per player): every timed game runs at `factor` of its pace —
/// spawns, falls, walks and clocks take 1.5× as long. Read through `ArcadeModel.timeScale` / `paced(_:)`.
enum LudusPace {
    static let key = "ludus_relaxed_timing"
    static let stretch = 1.5
    static var relaxed: Bool {
        get {
            #if DEBUG
            if ProcessInfo.processInfo.environment["LUDUS_RELAXED"] != nil { return true }
            #endif
            return LudusStore.defaults.bool(forKey: key)
        }
        set { LudusStore.defaults.set(newValue, forKey: key) }
    }
    static var factor: Double { relaxed ? stretch : 1 }
}

// MARK: Colour-blind-safe swatches

/// The arcade's colour-puzzle palette: Okabe–Ito-style hues with real lightness steps (dark red,
/// mid blue, light bluish green, bright yellow), so every pair stays ≥ ΔE 38 apart under deutan and
/// protan simulation (Machado 2009) — and every colour also wears its own pattern
/// (`SwatchPattern`), so no puzzle hangs on hue alone.
enum CVDSafe {
    static let red: UInt = 0xc8361e
    static let blue: UInt = 0x2a64c4
    static let green: UInt = 0x5cc8a0
    static let yellow: UInt = 0xf6dc3a
}

/// A texture laid over a colour so it can be told apart without seeing the hue. The house mapping,
/// the same in every game: red = diagonal stripes, blue = dots, green = chevrons, yellow = plain.
enum SwatchPattern {
    case plain, stripes, dots, chevrons

    /// The pattern's ink on its own colour. Red's stripes are DARK, so the red stays a dark swatch
    /// (white stripes lifted it toward the light green's lightness under deutan simulation).
    var ink: Color {
        switch self {
        case .stripes: return .black.opacity(0.34)
        case .chevrons: return Color(hex: 0x14402e).opacity(0.5)
        default: return .white.opacity(0.6)
        }
    }
}

/// Draws `pattern` across its frame in `ink`; `unit` is the repeat in points.
struct SwatchPatternView: View {
    let pattern: SwatchPattern
    var ink: Color = .white.opacity(0.55)
    var unit: CGFloat = 8
    var body: some View {
        Canvas { ctx, size in
            let u = max(3, unit)
            switch pattern {
            case .plain: break
            case .stripes:
                var p = Path()
                var x = -size.height
                while x < size.width + size.height {
                    p.move(to: CGPoint(x: x, y: size.height)); p.addLine(to: CGPoint(x: x + size.height, y: 0))
                    x += u
                }
                ctx.stroke(p, with: .color(ink), lineWidth: u * 0.38)
            case .dots:
                var row = 0
                var y = u * 0.5
                while y < size.height + u {
                    var x = row.isMultiple(of: 2) ? u * 0.5 : u
                    while x < size.width + u {
                        let r = u * 0.24
                        ctx.fill(Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)), with: .color(ink))
                        x += u
                    }
                    y += u * 0.87; row += 1
                }
            case .chevrons:
                var p = Path()
                var y = u * 0.3
                while y < size.height + u {
                    var x = -u
                    var up = true
                    p.move(to: CGPoint(x: x, y: y + u * 0.5))
                    while x < size.width + u {
                        x += u * 0.5
                        p.addLine(to: CGPoint(x: x, y: up ? y : y + u * 0.5))
                        up.toggle()
                    }
                    y += u
                }
                ctx.stroke(p, with: .color(ink), style: StrokeStyle(lineWidth: u * 0.22, lineCap: .round, lineJoin: .round))
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

extension Shape {
    /// The shape filled with `style`, with `pattern` laid over it (clipped to the shape).
    func fill<S: ShapeStyle>(_ style: S, pattern: SwatchPattern, ink: Color = .white.opacity(0.55),
                             unit: CGFloat = 8) -> some View {
        fill(style).overlay(SwatchPatternView(pattern: pattern, ink: ink, unit: unit).clipShape(self))
    }
}
