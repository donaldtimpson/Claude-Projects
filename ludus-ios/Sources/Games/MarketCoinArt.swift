import SwiftUI

// MARK: - Coin emblems
//
// The silver coins used to differ only by size. Each now carries a picture a child can tell
// apart, drawn bold enough to read at 30 pt: the penny's union shield (its reverse since 2010),
// the nickel's Monticello (Jefferson's house: steps, columns, a dome), the dime's torch (its
// reverse since 1946), and — because the quarter's reverse keeps changing — Washington's head
// from its obverse.

/// The emblem shape for a coin, in a unit-ish rect (fill it with the coin's low colour).
struct USCoinEmblem: Shape {
    let kind: USMoney
    func path(in r: CGRect) -> Path {
        switch kind {
        case .penny: return shield(r)
        case .nickel: return monticello(r)
        case .dime: return torch(r)
        default: return washington(r)
        }
    }

    private func pt(_ r: CGRect, _ x: CGFloat, _ y: CGFloat) -> CGPoint {
        CGPoint(x: r.minX + x * r.width, y: r.minY + y * r.height)
    }

    /// The union shield: a top bar over a shield of stripes.
    private func shield(_ r: CGRect) -> Path {
        var p = Path()
        p.addRect(CGRect(origin: pt(r, 0.12, 0.08), size: CGSize(width: r.width * 0.76, height: r.height * 0.2)))
        // Six stripes, each clipped to the shield's curve (drawn as tapering bars).
        let n = 6
        for i in 0..<n {
            let x0 = 0.12 + CGFloat(i) * 0.76 / CGFloat(n)
            let w = 0.76 / CGFloat(n) * 0.62
            let mid = x0 + w / 2
            let bottom = 0.92 - pow(abs(mid - 0.5) / 0.38, 2) * 0.34
            p.addRect(CGRect(origin: pt(r, x0, 0.3), size: CGSize(width: r.width * w, height: r.height * (bottom - 0.3))))
        }
        return p
    }

    /// Monticello: steps, a row of columns, a pediment and a dome.
    private func monticello(_ r: CGRect) -> Path {
        var p = Path()
        p.addRect(CGRect(origin: pt(r, 0.04, 0.84), size: CGSize(width: r.width * 0.92, height: r.height * 0.1)))   // steps
        p.addRect(CGRect(origin: pt(r, 0.1, 0.76), size: CGSize(width: r.width * 0.8, height: r.height * 0.07)))
        for i in 0..<4 {                                                                                              // columns
            let x = 0.24 + CGFloat(i) * 0.16
            p.addRect(CGRect(origin: pt(r, x - 0.035, 0.5), size: CGSize(width: r.width * 0.07, height: r.height * 0.26)))
        }
        p.addRect(CGRect(origin: pt(r, 0.14, 0.44), size: CGSize(width: r.width * 0.72, height: r.height * 0.06)))  // lintel
        p.move(to: pt(r, 0.12, 0.44)); p.addLine(to: pt(r, 0.5, 0.3)); p.addLine(to: pt(r, 0.88, 0.44)); p.closeSubpath() // pediment
        p.addRect(CGRect(origin: pt(r, 0.34, 0.24), size: CGSize(width: r.width * 0.32, height: r.height * 0.07)))  // drum
        p.move(to: pt(r, 0.34, 0.25))                                                                                // dome
        p.addQuadCurve(to: pt(r, 0.66, 0.25), control: pt(r, 0.5, -0.02))
        p.closeSubpath()
        return p
    }

    /// The torch: a tapering handle, a cup, and a flame.
    private func torch(_ r: CGRect) -> Path {
        var p = Path()
        p.move(to: pt(r, 0.42, 0.42)); p.addLine(to: pt(r, 0.58, 0.42))
        p.addLine(to: pt(r, 0.54, 0.96)); p.addLine(to: pt(r, 0.46, 0.96)); p.closeSubpath()
        p.addRoundedRect(in: CGRect(origin: pt(r, 0.32, 0.34), size: CGSize(width: r.width * 0.36, height: r.height * 0.1)),
                         cornerSize: CGSize(width: 2, height: 2))
        p.move(to: pt(r, 0.5, 0.02))                                                                                  // flame
        p.addCurve(to: pt(r, 0.5, 0.33), control1: pt(r, 0.78, 0.18), control2: pt(r, 0.72, 0.33))
        p.addCurve(to: pt(r, 0.5, 0.02), control1: pt(r, 0.28, 0.33), control2: pt(r, 0.3, 0.16))
        p.closeSubpath()
        return p
    }

    /// Washington's head (facing left), the quarter's obverse since 1932 — its reverse has changed
    /// many times (eagle, state and park designs, women), so no reverse is drawn as "the" quarter.
    private func washington(_ r: CGRect) -> Path {
        var p = USProfile().path(in: CGRect(origin: pt(r, 0.18, 0.04), size: CGSize(width: r.width * 0.64, height: r.height * 0.84)))
        // His tied-back queue of hair, so the head reads as Washington's and not a plain bust.
        p.addEllipse(in: CGRect(origin: pt(r, 0.68, 0.34), size: CGSize(width: r.width * 0.16, height: r.height * 0.14)))
        return p
    }
}
