import CoreText
import AppKit
// gen CHARS(comma codes) SIZES(comma) DECIMALS — prints ios_advances.txt rows: "<family> <weight> <size> em,em,…"
// (each character's advance in SF Rounded / New York, as one-character CTLines: tracking included)
let args = Array(CommandLine.arguments.dropFirst())
let chars = args[0].split(separator: ",").map { Character(UnicodeScalar(UInt32($0)!)!) }
let sizes = args[1].split(separator: ",").map { Double($0)! }
let dec = Int(args[2])!
let weights: [(Int, NSFont.Weight)] = [(400, .regular), (500, .medium), (600, .semibold), (700, .bold), (800, .heavy), (900, .black)]
for (name, design) in [("rounded", NSFontDescriptor.SystemDesign.rounded), ("serif", NSFontDescriptor.SystemDesign.serif)] {
    for (w, nw) in weights {
        for s in sizes {
            let base = NSFont.systemFont(ofSize: CGFloat(s), weight: nw)
            let f = NSFont(descriptor: base.fontDescriptor.withDesign(design)!, size: CGFloat(s))!
            let vals = chars.map { c -> String in
                let a = NSAttributedString(string: String(c), attributes: [.font: f])
                let line = CTLineCreateWithAttributedString(a)
                let wd = CTLineGetTypographicBounds(line, nil, nil, nil) / s
                return String(format: "%.\(dec)f", wd)
            }
            let sz = s == s.rounded() ? String(Int(s)) : String(s)
            print("\(name) \(w) \(sz) " + vals.joined(separator: ","))
        }
    }
}
