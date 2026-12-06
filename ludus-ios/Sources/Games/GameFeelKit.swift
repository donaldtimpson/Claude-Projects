import SwiftUI

// MARK: - Game feel kit: small one-shot effects games share
//
// Cheap, Core-Animation-only juice (a state flip inside `withAnimation`, never per-frame work):
//   • `shellFrame` reports a view's frame in the shell's coordinate space, so a model can turn a
//     local point into the `model.burst(at:)` point;
//   • `FeelRipple` — rings spreading on water (a ship docking, a splash);
//   • `FeelDust` — a puff of dust or smoke kicked up from a point;
//   • `FeelBump` — a one-shot nudge (offset + scale) driven by an animated 0 → 1 value.
// Show a one-shot with `.id(trigger)` so each new trigger re-creates (and replays) it.

extension View {
    /// Calls `set` with this view's frame in the shell's coordinate space (`ArcadeShellSpace`),
    /// now and whenever it moves.
    func shellFrame(_ set: @escaping (CGRect) -> Void) -> some View {
        background(GeometryReader { p in
            let f = p.frame(in: .named(ArcadeShellSpace.name))
            Color.clear
                .onAppear { set(f) }
                .onChange(of: f) { set($0) }
        })
    }
}

/// Rings spreading out on water from a point, fading as they go.
struct FeelRipple: View {
    var color: Color = .white
    var size: CGFloat = 120
    var rings = 3
    @State private var go = false

    var body: some View {
        ZStack {
            ForEach(0..<rings, id: \.self) { i in
                Ellipse()
                    .stroke(color, lineWidth: 3 - CGFloat(i) * 0.6)
                    .frame(width: size, height: size * 0.55)
                    .scaleEffect(go ? 1 : 0.12)
                    .opacity(go ? 0 : 0.95)
                    .animation(.easeOut(duration: 0.9 * ArcadeFX.hold).delay(Double(i) * 0.16 * ArcadeFX.hold), value: go)
            }
        }
        .frame(width: 10, height: 10)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear { go = true }
    }
}

/// A puff of dust (or smoke, or steam) from a point: soft blobs rolling out low and up, fading.
struct FeelDust: View {
    var color: Color = Color(hex: 0xd9bd8a)
    var count = 8
    var spread: CGFloat = 60
    var rise: CGFloat = 26
    var blob: CGFloat = 26
    var seed = 0
    @State private var go = false

    var body: some View {
        ZStack {
            ForEach(0..<count, id: \.self) { i in
                let a = Double(i) / Double(count) * .pi + .pi + Double(libHash(i, seed)) * 0.4   // the upper half
                let r = spread * (0.6 + 0.6 * libHash(i + 5, seed))
                let s = blob * (0.7 + 0.6 * libHash(i + 9, seed))
                Circle()
                    .fill(color)
                    .frame(width: s, height: s)
                    .scaleEffect(go ? 1.5 : 0.4)
                    .offset(x: go ? CGFloat(cos(a)) * r : 0,
                            y: go ? CGFloat(sin(a)) * r * 0.45 - rise * (0.5 + libHash(i + 3, seed)) : 0)
                    .opacity(go ? 0 : 0.85)
            }
        }
        .frame(width: 10, height: 10)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear { withAnimation(.easeOut(duration: 0.75 * ArcadeFX.hold)) { go = true } }
    }
}

/// A one-shot nudge: each time `t` animates up by 1 (feed it a counter) the view moves out by
/// (`dx`, `dy`), grows by `grow` and settles back (a half sine), e.g. a camera lurch or a seat hop.
struct FeelBump: GeometryEffect {
    var t: CGFloat
    var dx: CGFloat = 0
    var dy: CGFloat = 0
    var grow: CGFloat = 0
    var animatableData: CGFloat {
        get { t }
        set { t = newValue }
    }
    func effectValue(size: CGSize) -> ProjectionTransform {
        // Reduce Motion: a hop/lurch stands still.
        let k = LudusMotion.reduced ? 0 : sin(.pi * (t - floor(t)))
        let s = 1 + grow * k
        let move = CGAffineTransform(translationX: dx * k, y: dy * k)
        // Scale about the middle.
        let scale = CGAffineTransform(translationX: size.width / 2, y: size.height / 2)
            .scaledBy(x: s, y: s)
            .translatedBy(x: -size.width / 2, y: -size.height / 2)
        return ProjectionTransform(scale.concatenating(move))
    }
}
