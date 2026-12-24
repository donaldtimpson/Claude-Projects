import CoreText
import AppKit
// genk CHARS SIZE DECIMALS — ios_kerning.txt lines: "<family> <weight> a:b:em,…" (pair width minus the two
// one-character widths, nonzero pairs only, letters/punctuation pairs with no space)
let args = Array(CommandLine.arguments.dropFirst())
let codes = args[0].split(separator: ",").map { UInt32($0)! }.filter { $0 != 32 }
let s = Double(args[1])!
let dec = Int(args[2])!
let weights: [(Int, NSFont.Weight)] = [(400, .regular), (500, .medium), (600, .semibold), (700, .bold), (800, .heavy), (900, .black)]
func width(_ t: String, _ f: NSFont) -> Double {
    CTLineGetTypographicBounds(CTLineCreateWithAttributedString(NSAttributedString(string: t, attributes: [.font: f])), nil, nil, nil)
}
for (name, design) in [("rounded", NSFontDescriptor.SystemDesign.rounded), ("serif", NSFontDescriptor.SystemDesign.serif)] where args.count < 4 || args[3] == name {
    for (w, nw) in weights {
        let base = NSFont.systemFont(ofSize: CGFloat(s), weight: nw)
        let f = NSFont(descriptor: base.fontDescriptor.withDesign(design)!, size: CGFloat(s))!
        var one: [UInt32: Double] = [:]
        for c in codes { one[c] = width(String(UnicodeScalar(c)!), f) }
        var out: [String] = []
        for a in codes { for b in codes {
            let k = (width(String(UnicodeScalar(a)!) + String(UnicodeScalar(b)!), f) - one[a]! - one[b]!) / s
            let str = String(format: "%.\(dec)f", k)
            if Double(str)! != 0 { out.append("\(a):\(b):\(str)") }
        } }
        print("\(name) \(w)" + (args.count > 4 ? " " + args[4] : "") + " " + out.joined(separator: ","))
    }
}
