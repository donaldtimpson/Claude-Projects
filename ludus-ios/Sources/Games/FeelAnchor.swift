import SwiftUI

// MARK: - Feel anchors: where in the shell a game's answer lands
//
// `model.burst(at:)` wants a point in the shell's coordinate space. A game marks the view where its
// answer lands (the bus, the animal, the mouth …) with `.feelAnchor { model.anchor = $0 }`; the
// centre is reported whenever the layout moves it (never per frame), and the game hands the stored
// point to `model.burst(at:)` at the hit.

extension View {
    /// Reports this view's centre in shell coordinates (`ArcadeShellSpace`) on appear and whenever
    /// its layout moves it.
    func feelAnchor(_ report: @escaping (CGPoint) -> Void) -> some View {
        background(GeometryReader { p in
            let f = p.frame(in: .named(ArcadeShellSpace.name))
            let c = CGPoint(x: f.midX, y: f.midY)
            Color.clear
                .onAppear { report(c) }
                .onChange(of: c) { report($0) }
        })
    }
}

/// A one-shot hop: `trigger` bumps → the content springs up `height` and settles back.
struct FeelHop: ViewModifier {
    let trigger: Int
    var height: CGFloat = 12
    var delay: Double = 0
    @State private var up = false
    func body(content: Content) -> some View {
        content
            .offset(y: up ? -height : 0)
            .onChange(of: trigger) { _ in
                guard !LudusMotion.reduced else { return }   // Reduce Motion: no hop
                DispatchQueue.main.asyncAfter(deadline: .now() + delay) {
                    withAnimation(.easeOut(duration: 0.14)) { up = true }
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.14) {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.45)) { up = false }
                    }
                }
            }
    }
}

/// A one-shot head-shake ("bleh"): `trigger` bumps → a quick side-to-side wobble that dies away.
struct FeelShake: ViewModifier {
    let trigger: Int
    var amount: CGFloat = 8
    var degrees: Double = 0
    @State private var t: CGFloat = 1
    func body(content: Content) -> some View {
        content
            .modifier(FeelWobble(t: t, amount: amount, degrees: degrees))
            // Under Reduce Motion the wobble stands still and the view dims for a moment instead.
            .modifier(ReducedShakeFade(t: LudusMotion.reduced ? t : 1))
            .onChange(of: trigger) { _ in
                t = 0
                withAnimation(.linear(duration: 0.55)) { t = 1 }
            }
    }
}

private struct FeelWobble: GeometryEffect {
    var t: CGFloat
    var amount: CGFloat
    var degrees: Double
    var animatableData: CGFloat {
        get { t }
        set { t = newValue }
    }
    func effectValue(size: CGSize) -> ProjectionTransform {
        guard !LudusMotion.reduced else { return ProjectionTransform(.identity) }   // Reduce Motion: no shake
        guard t > 0, t < 1 else { return ProjectionTransform(.identity) }
        let s = sin(t * .pi * 6) * (1 - t)
        var a = CGAffineTransform(translationX: size.width / 2, y: size.height / 2)
        a = a.rotated(by: CGFloat(degrees * .pi / 180) * s)
        a = a.translatedBy(x: -size.width / 2 + amount * s, y: -size.height / 2)
        return ProjectionTransform(a)
    }
}

extension View {
    func feelHop(_ trigger: Int, height: CGFloat = 12, delay: Double = 0) -> some View {
        modifier(FeelHop(trigger: trigger, height: height, delay: delay))
    }
    func feelShake(_ trigger: Int, amount: CGFloat = 8, degrees: Double = 0) -> some View {
        modifier(FeelShake(trigger: trigger, amount: amount, degrees: degrees))
    }
}
