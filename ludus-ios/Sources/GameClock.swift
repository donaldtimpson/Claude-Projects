import SwiftUI
import UIKit

// MARK: - Frame budget: GameClock (per-frame play) and AmbientLayer (scenery that moves on its own)
//
// The rules (see README "Frame budget"; measure with tools/perfcheck.sh):
//   • No static scenery inside a TimelineView or a per-frame Canvas — draw it once.
//   • Ambience (drifting clouds, a flickering beacon, embers, smoke, foil glints) is played by Core
//     Animation (`AmbientLayer`): the render server moves pre-drawn sprites and the app does no
//     per-frame work. Every animated layer costs the render server ~0.3–0.6% CPU on every frame,
//     so keep it to a few dozen sprites; a field of many tiny twinklers (a starry sky) is cheaper
//     as one small Canvas in a GameClock that pauses off play.
//   • Per-frame play uses `GameClock`: ≤30 Hz, paused whenever the model isn't `.playing` or
//     nothing is moving. 60 Hz only for rhythm timing (`rhythm: true`).
//   • Never animate a shadow's or blur's radius/colour forever — pulse the opacity/scale of a
//     pre-drawn glow instead.
//   • No per-frame `@Published` on ArcadeModel subclasses (every change re-renders the whole game).

/// The one per-frame clock for play: a TimelineView capped at 30 Hz (or lower `fps`; 60 with
/// `rhythm`) that stops ticking whenever `paused` is true.
struct GameClock<Content: View>: View {
    var paused: Bool
    var rhythm = false
    var fps: Double = 30
    @ViewBuilder var content: (Date) -> Content

    init(paused: Bool, rhythm: Bool = false, fps: Double = 30, @ViewBuilder content: @escaping (Date) -> Content) {
        self.paused = paused; self.rhythm = rhythm; self.fps = fps; self.content = content
    }
    /// Ticks only while `phase == .playing` and the caller says something is `moving`.
    init(_ phase: ArcadeModel.Phase, moving: Bool = true, rhythm: Bool = false, fps: Double = 30,
         @ViewBuilder content: @escaping (Date) -> Content) {
        self.init(paused: phase != .playing || !moving, rhythm: rhythm, fps: fps, content: content)
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: rhythm ? 1.0 / 60 : 1.0 / min(30, max(1, fps)), paused: paused)) { tl in
            content(tl.date)
        }
    }
}

// MARK: - AmbientLayer

/// A picture drawn once (SwiftUI `GraphicsContext`, centred on its own frame) and shared by any
/// number of sprites.
final class AmbientArt {
    let size: CGSize
    private let make: @MainActor (CGFloat) -> CGImage?
    private var cache: (scale: CGFloat, image: CGImage?)?
    init(_ size: CGSize, draw: @escaping (inout GraphicsContext, CGSize) -> Void) {
        self.size = size
        make = { scale in
            let r = ImageRenderer(content: Canvas { ctx, sz in draw(&ctx, sz) }.frame(width: size.width, height: size.height))
            r.scale = scale
            return r.cgImage
        }
    }
    /// A SwiftUI view (no UIKit inside) drawn once into a `size` frame.
    init<V: View>(_ size: CGSize, view: V) {
        self.size = size
        make = { scale in
            let r = ImageRenderer(content: view.frame(width: size.width, height: size.height))
            r.scale = scale
            return r.cgImage
        }
    }

    @MainActor func image(scale: CGFloat) -> CGImage? {
        if let c = cache, c.scale == scale { return c.image }
        let img = make(scale)
        cache = (scale, img)
        return img
    }
}

/// A picture that bobs up and down forever (a pointing hand, a hint), played by Core Animation:
/// `content` is drawn once and the render server moves it ±`amplitude`, easing each way over
/// `period` (= SwiftUI's `.offset(y: bob ? a : -a)` with `.easeInOut(duration: period / 2)
/// .repeatForever(autoreverses: true)`, which re-rendered the screen every frame). Stepped at 15 fps,
/// the home map's ambience clock. `content` must not contain UIKit views.
struct AmbientBob<Content: View>: View {
    var amplitude: CGFloat = 6
    var period: Double = 1.2
    @ViewBuilder var content: Content

    var body: some View {
        content.hidden().overlay(
            GeometryReader { g in
                let pad: CGFloat = 12, size = g.size, a = Double(amplitude), period = period
                let art = AmbientArt(CGSize(width: size.width + pad * 2, height: size.height + pad * 2),
                                     view: content.frame(width: size.width, height: size.height))
                AmbientLayer(fps: 15) { box in
                    [AmbientSprite(art: art, center: CGPoint(x: box.width / 2, y: box.height / 2), tracks: [
                        AmbientTrack(keyPath: "transform.translation.y", period: period) { -a + 2 * a * ambientBreath($0, period: period) }])]
                }
                .frame(width: size.width, height: size.height)
            }
        )
    }
}

/// One animated property of a sprite: `value(t)` for t in 0..<period seconds, looped forever.
/// Key paths: "position.x", "position.y", "transform.translation.x/y", "transform.scale",
/// "transform.scale.x/y", "transform.rotation.z", "opacity".
struct AmbientTrack {
    let keyPath: String
    let period: Double
    let value: (Double) -> Double
}

struct AmbientSprite {
    var art: AmbientArt
    var center: CGPoint
    var opacity: Double = 1
    var tracks: [AmbientTrack] = []
}

/// Sprites moved by Core Animation, sampled at `fps` on a grid shared by every AmbientLayer (so two
/// layers never interleave their steps into extra redraws). `build` lays them out for the view's
/// size; it runs again only when the size changes. `paused` freezes them in place. Under Reduce
/// Motion the sprites hold still. Draws nothing under hit testing.
struct AmbientLayer: View {
    var fps: Double = 24
    var paused = false
    let build: (CGSize) -> [AmbientSprite]

    var body: some View {
        AmbientLayerRep(fps: fps, paused: paused, build: build)
            .allowsHitTesting(false).accessibilityHidden(true)
    }
}

/// A breathing pulse: 0 → 1 → 0 over `period`, easing each way — the curve of SwiftUI's
/// `.easeInOut(duration: period / 2).repeatForever(autoreverses: true)`, for an `AmbientTrack`.
func ambientBreath(_ t: Double, period: Double) -> Double {
    let u = t / (period / 2), x = u <= 1 ? u : 2 - u
    return x * x * (3 - 2 * x)
}

/// Begin time (layer time) for a loop of `period`, so that its phase is the same function of the
/// clock for every layer that uses it, whenever it was added.
func ambientPhaseStart(_ layer: CALayer, period: Double) -> CFTimeInterval {
    let now = CACurrentMediaTime()
    return layer.convertTime(now - now.truncatingRemainder(dividingBy: period), from: nil)
}

/// A looping discrete keyframe track stepped at `fps` (whole steps, so it lands on the shared grid).
func ambientStepped(_ keyPath: String, period: Double, fps: Double, _ value: (Double) -> Double) -> CAKeyframeAnimation {
    let n = max(2, Int((period * fps).rounded()))
    let a = CAKeyframeAnimation(keyPath: keyPath)
    let p = Double(n) / fps
    a.values = (0..<n).map { NSNumber(value: value(Double($0) * p / Double(n))) }
    a.calculationMode = .discrete
    a.duration = p
    a.repeatCount = .infinity
    a.isRemovedOnCompletion = false
    return a
}

private struct AmbientLayerRep: UIViewRepresentable {
    let fps: Double, paused: Bool
    let build: (CGSize) -> [AmbientSprite]
    func makeUIView(context: Context) -> AmbientView { AmbientView() }
    func updateUIView(_ v: AmbientView, context: Context) {
        v.fps = fps; v.build = build
        v.setPaused(paused)
    }
}

final class AmbientView: UIView {
    var fps: Double = 24
    var build: ((CGSize) -> [AmbientSprite])?
    private var builtFor: CGSize = .zero
    private var sprites: [(CALayer, AmbientSprite)] = []
    private var isPausedNow = false

    override init(frame: CGRect) { super.init(frame: frame); isUserInteractionEnabled = false; backgroundColor = .clear }
    required init?(coder: NSCoder) { fatalError() }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard bounds.size != builtFor, bounds.width > 0, bounds.height > 0, let build, let window else { return }
        builtFor = bounds.size
        sprites.forEach { $0.0.removeFromSuperlayer() }
        // Pixels per point on screen, including any scale the view sits under (LudusStage scales
        // iPad screens up ~1.3×), so the pre-drawn sprites stay crisp.
        let staged = convert(CGRect(x: 0, y: 0, width: 100, height: 100), to: window).width / 100
        let scale = window.screen.scale * max(1, min(2, staged))
        CATransaction.begin(); CATransaction.setDisableActions(true)
        sprites = build(bounds.size).map { s in
            let l = CALayer()
            l.contents = s.art.image(scale: max(1, scale))
            l.contentsScale = max(1, scale)
            l.bounds = CGRect(origin: .zero, size: s.art.size)
            l.position = s.center
            l.opacity = Float(s.opacity)
            layer.addSublayer(l)
            return (l, s)
        }
        CATransaction.commit()
        startAnimations()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil && sprites.isEmpty { builtFor = .zero; setNeedsLayout() }   // built on the first layout in a window
        startAnimations()
    }

    private func startAnimations() {
        sprites.forEach { $0.0.removeAllAnimations() }
        guard window != nil, !LudusMotion.reduced else { return }
        for (l, s) in sprites {
            for (i, t) in s.tracks.enumerated() {
                let a = ambientStepped(t.keyPath, period: t.period, fps: fps, t.value)
                a.beginTime = ambientPhaseStart(l, period: a.duration)
                l.add(a, forKey: "amb\(i)")
            }
        }
        if isPausedNow { freeze() }
    }

    func setPaused(_ p: Bool) {
        guard p != isPausedNow else { return }
        isPausedNow = p
        if p { freeze() } else {
            let paused = layer.timeOffset
            layer.speed = 1; layer.timeOffset = 0; layer.beginTime = 0
            layer.beginTime = layer.convertTime(CACurrentMediaTime(), from: nil) - paused
        }
    }

    private func freeze() {
        let t = layer.convertTime(CACurrentMediaTime(), from: nil)
        layer.speed = 0; layer.timeOffset = t
    }
}
