#!/usr/bin/env python3
"""Mechanical fidelity audit: Strokes.swift/DrawLibrary.swift vs Strokes.kt/DrawLibrary.kt.

1. Parses both sources with a tiny expression parser into canonical records and diffs them.
2. Writes a fixture (from the SWIFT side only) with every field + sampled points computed
   by a Python port of Strokes.parse, for the JVM test DrawFidelityTest to compare against.
"""
import math, re, sys, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SW_STROKES = f"{ROOT}/ios/Sources/Strokes.swift"
SW_LIB = f"{ROOT}/ios/Sources/DrawLibrary.swift"
KT_DIR = f"{ROOT}/android/app/src/main/java/com/timpson/sounditout/draw"
KT_STROKES = f"{KT_DIR}/Strokes.kt"
KT_LIB = f"{KT_DIR}/DrawLibrary.kt"
FIXTURE = f"{ROOT}/android/app/src/test/resources/draw-fidelity.tsv"

# ---------------------------------------------------------------- tokenizer / parser
TOK = re.compile(r'''\s+|//[^\n]*|("(?:[^"\\]|\\.)*")|(0x[0-9A-Fa-f]+L?|\d+\.\d*f?|\.\d+f?|\d+f?)|([A-Za-z_][A-Za-z_0-9]*)|(.)''')

def tokenize(s):
    out = []
    for m in TOK.finditer(s):
        if m.group(1): out.append(("str", bytes(m.group(1)[1:-1], "utf-8").decode("unicode_escape").encode("latin-1").decode("utf-8") if "\\" in m.group(1) else m.group(1)[1:-1]))
        elif m.group(2):
            t = m.group(2).rstrip("Lf")
            out.append(("num", int(t, 16) if t.startswith("0x") else float(t)))
        elif m.group(3): out.append(("id", m.group(3)))
        elif m.group(4): out.append(("p", m.group(4)))
    return out

class P:
    def __init__(self, toks): self.t = toks; self.i = 0
    def peek(self, k=0): return self.t[self.i + k] if self.i + k < len(self.t) else (None, None)
    def eat(self, v=None):
        tok = self.t[self.i]
        if v is not None and tok[1] != v: raise SyntaxError(f"want {v} got {tok} at {self.i}: {self.t[self.i-5:self.i+5]}")
        self.i += 1; return tok
    def expr(self):
        k, v = self.peek()
        if v == "-": self.eat(); e = self.expr(); return ("num", -e[1])
        if k == "str": self.eat(); e = ("str", v)
        elif k == "num": self.eat(); e = ("num", v)
        elif k == "id": self.eat(); e = ("id", v)
        elif v == ".": self.eat(); e = ("member", self.eat()[1])
        elif v == "[": self.eat(); e = ("list", [a for _, a in self.args("]")])
        else: raise SyntaxError(f"bad {k} {v}")
        while True:
            k, v = self.peek()
            if v == "(": self.eat(); e = ("call", e, self.args(")"))
            elif v == "." and self.peek(1)[0] == "id": self.eat(); e = ("dot", e, self.eat()[1])
            else: return e
    def args(self, close):
        out = []
        while self.peek()[1] != close:
            label = None
            if self.peek()[0] == "id" and self.peek(1)[1] in (":", "=") and self.peek(2)[1] != "=":
                label = self.eat()[1]; self.eat()
            out.append((label, self.expr()))
            if self.peek()[1] == ",": self.eat()
        self.eat(close)
        return out

def block(src, start_pat, open_ch, close_ch):
    i = src.index(start_pat) + len(start_pat)
    assert src[i - 1] == open_ch
    depth, j = 1, i
    in_str = False
    while depth:
        c = src[j]
        if c == '"' and src[j - 1] != "\\": in_str = not in_str
        elif not in_str:
            if c == open_ch: depth += 1
            elif c == close_ch: depth -= 1
        j += 1
    return src[i:j - 1]

def map_literal(src, name, lang):
    if lang == "swift":
        body = block(src, f"static let {name}: [String: String] = [", "[", "]")
        return dict(re.findall(r'"([^"]+)":\s*"([^"]*)"', body))
    body = block(src, f"val {name}: Map<String, String> = mapOf(", "(", ")")
    return dict(re.findall(r'"([^"]+)"\s+to\s+"([^"]*)"', body))

def consts(src):
    return {n: int(v, 16) for n, v in re.findall(r'(?:(\w+):\s*UInt|const val (\w+))\s*=\s*0x([0-9A-Fa-f]+)L?', src) and
            [(a or b, v) for a, b, v in re.findall(r'(?:(\w+):\s*UInt|const val (\w+))\s*=\s*0x([0-9A-Fa-f]+)L?', src)]}

# ---------------------------------------------------------------- canonical model
def fmt_d(x):  # Swift "\(Double)" / Kotlin "$Double" for these simple values
    r = repr(float(x))
    return r

def canon_part(kind, path, closed=False, fill=None, ink=None, wiggle=None, area=None, say=None, options=None):
    return dict(kind=kind, path=path, closed=closed, fill=fill, ink=ink, wiggle=wiggle, area=area, say=say,
                options=tuple(options) if options else None)

def ev(e, C):
    t = e[0]
    if t in ("num", "str"): return e[1]
    if t == "id":
        if e[1] in ("true", "false"): return e[1] == "true"
        if e[1] == "null" or e[1] == "nil": return None
        return C[e[1]]
    if t == "list": return [ev(x, C) for x in e[1]]
    raise ValueError(e)

def swift_lib(src):
    C = consts(src)
    body = block(src, "static let all: [DrawPicture] = [", "[", "]")
    p = P(tokenize(body + "]"))
    items = p.args("]")
    out = []
    for _, it in items:
        assert it[0] == "call" and it[1] == ("id", "DrawPicture")
        a = {l: v for l, v in it[2]}
        pic = dict(name=a["name"][1], parts=[swift_part(x, C) for x in a["parts"][1]],
                   stickers=[swift_sticker(x, C) for x in a.get("stickers", ("list", []))[1]],
                   motion=a.get("motion", ("member", "bob"))[1],
                   particles=swift_particles(a.get("particles", ("member", "sparkles"))))
        out.append(pic)
    return out

def pt(e, C):
    assert e[0] == "call" and e[1][1] == "CGPoint"
    a = {l: ev(v, C) for l, v in e[2]}
    return (float(a["x"]), float(a["y"]))

def swift_wiggle(e, C):
    assert e[0] == "call" and e[1] == ("member", "init")
    a = {l: v for l, v in e[2]}
    return (*pt(a["anchor"], C), float(ev(a["degrees"], C)), float(ev(a["speed"], C)) if "speed" in a else 2.2)

def swift_part(e, C):
    assert e[0] == "call" and e[1][0] == "member"
    fn = e[1][1]; args = e[2]
    pos = [v for l, v in args if l is None]; kw = {l: v for l, v in args if l}
    g = lambda k, d=None: ev(kw[k], C) if k in kw else d
    wig = swift_wiggle(kw["wiggle"], C) if "wiggle" in kw else None
    if fn == "trace":
        return canon_part("trace", ev(pos[0], C), g("closed", False), g("fill"), g("ink"), wig)
    if fn == "choose":
        opts = ev(pos[0], C)
        return canon_part("trace", opts[0], g("closed", False), g("fill"), g("ink"), wig, say=g("say"), options=opts)
    if fn == "free":
        r = pos[0]; a = {l: float(ev(v, C)) for l, v in r[2]}
        return canon_part("free", g("sample"), ink=g("ink"), area=(a["x"], a["y"], a["width"], a["height"]), say=g("say"))
    if fn == "dot":
        x, y = float(ev(pos[0], C)), float(ev(pos[1], C))
        return canon_part("dot", f"D {fmt_d(x)} {fmt_d(y)}", ink=g("ink"))
    if fn == "given":
        if "ink_" in kw: return canon_part("given", ev(pos[0], C), False, None, g("ink_"))
        return canon_part("given", ev(pos[0], C), g("closed", False), g("fill"))
    raise ValueError(fn)

def swift_sticker(e, C):
    a = {l: v for l, v in e[2]}
    return (a["emoji"][1], pt(a["at"], C) if "at" in a else None, float(ev(a["size"], C)) if "size" in a else 0.16)

def swift_particles(e):
    if e[0] == "member": return e[1]
    assert e[0] == "call" and e[1] == ("member", "smoke")
    return ("smoke", pt(e[2][0][1], {}))

def kt_lib(src):
    C = consts(src)
    body = block(src, "val all: List<DrawPicture> = listOf(", "(", ")")
    p = P(tokenize(body + ")"))
    items = p.args(")")
    out = []
    for _, it in items:
        assert it[0] == "call" and it[1] == ("id", "DrawPicture"), it
        args = it[2]
        names = ["name", "parts", "stickers", "motion", "particles"]
        a = {}
        for k, (l, v) in enumerate(args): a[l or names[k]] = v
        assert a["parts"][0] == "call" and a["parts"][1] == ("id", "listOf")
        stickers = a.get("stickers", ("call", ("id", "listOf"), []))
        motion = a["motion"][2].lower() if "motion" in a else "bob"
        pic = dict(name=a["name"][1], parts=[kt_part(v, C) for _, v in a["parts"][2]],
                   stickers=[kt_sticker(v, C) for _, v in stickers[2]],
                   motion=motion, particles=kt_particles(a.get("particles", ("dot", ("id", "DrawParticles"), "Sparkles"))))
        out.append(pic)
    return out

def kt_list(e, C):
    assert e[0] == "call" and e[1] == ("id", "listOf"), e
    return [ev(v, C) for _, v in e[2]]

def kt_bind(args, names):
    a = {}
    for k, (l, v) in enumerate(args): a[l or names[k]] = v
    return a

def kt_wig(e, C):
    assert e[0] == "call" and e[1] == ("id", "wig")
    a = kt_bind(e[2], ["x", "y", "deg", "speed"])
    return (float(ev(a["x"], C)), float(ev(a["y"], C)), float(ev(a["deg"], C)), float(ev(a["speed"], C)) if "speed" in a else 2.2)

def kt_part(e, C):
    assert e[0] == "call"
    callee = e[1]
    fn = callee[1] if callee[0] == "id" else callee[2]
    if fn == "trace":
        a = kt_bind(e[2], ["p", "closed", "fill", "ink", "wiggle"])
        g = lambda k, d=None: ev(a[k], C) if k in a else d
        return canon_part("trace", g("p"), g("closed", False), g("fill"), g("ink"), kt_wig(a["wiggle"], C) if "wiggle" in a else None)
    if fn == "choose":
        a = kt_bind(e[2], ["o", "closed", "fill", "ink", "wiggle", "say"])
        g = lambda k, d=None: ev(a[k], C) if k in a else d
        opts = kt_list(a["o"], C)
        return canon_part("trace", opts[0], g("closed", False), g("fill"), g("ink"),
                          kt_wig(a["wiggle"], C) if "wiggle" in a else None, say=g("say"), options=opts)
    if fn == "free":
        a = kt_bind(e[2], ["area", "sample", "ink", "say"])
        r = a["area"]; assert r[1] == ("id", "r")
        area = tuple(float(ev(v, C)) for _, v in r[2])
        return canon_part("free", ev(a["sample"], C), ink=ev(a["ink"], C) if "ink" in a else None, area=area, say=ev(a["say"], C))
    if fn == "dot":
        a = kt_bind(e[2], ["x", "y", "ink"])
        x, y = float(ev(a["x"], C)), float(ev(a["y"], C))
        return canon_part("dot", f"D {fmt_d(x)} {fmt_d(y)}", ink=ev(a["ink"], C) if "ink" in a else None)
    if fn == "given":
        a = kt_bind(e[2], ["p", "closed", "fill"])
        return canon_part("given", ev(a["p"], C), ev(a["closed"], C) if "closed" in a else False, ev(a["fill"], C) if "fill" in a else None)
    if fn == "givenInk":
        a = kt_bind(e[2], ["p", "ink"])
        return canon_part("given", ev(a["p"], C), False, None, ev(a["ink"], C))
    raise ValueError(fn)

def kt_sticker(e, C):
    assert e[1] == ("id", "s")
    v = [ev(x, C) for _, x in e[2]]
    if len(v) == 1: return (v[0], None, 0.16)
    return (v[0], (float(v[1]), float(v[2])), float(v[3]))

def kt_particles(e):
    if e[0] == "dot": return e[2].lower()
    assert e[0] == "call" and e[1] == ("dot", ("id", "DrawParticles"), "Smoke")
    ptc = e[2][0][1]; assert ptc[1] == ("id", "Pt")
    return ("smoke", tuple(float(v[1]) for _, v in ptc[2]))

# ---------------------------------------------------------------- scene / crayon
def swift_scene_map(src):
    body = block(src, "var scene: DrawScene {", "{", "}")
    m = {}
    for names, sc in re.findall(r'case ((?:"[^"]+",?\s*)+):\s*return \.(\w+)', body):
        for n in re.findall(r'"([^"]+)"', names): m[n] = sc
    m["*"] = re.search(r'default:\s*return \.(\w+)', body).group(1)
    return m

def kt_scene_map(src):
    body = block(src, "get() = when (name) {", "{", "}")
    m = {}
    for names, sc in re.findall(r'((?:"[^"]+",?\s*)+)->\s*DrawScene\.(\w+)', body):
        for n in re.findall(r'"([^"]+)"', names): m[n] = sc.lower()
    m["*"] = re.search(r'else\s*->\s*DrawScene\.(\w+)', body).group(1).lower()
    return m

def swift_looks(src):
    out = {}
    for n, a, b, g, h in re.findall(r'case \.(\w+): return \((0x\w+), (0x\w+), (0x\w+|nil), ([\d.]+)\)', src):
        out[n] = (int(a, 16), int(b, 16), None if g == "nil" else int(g, 16), float(h))
    return out

def kt_looks(src):
    out = {}
    for n, a, b, g, h in re.findall(r'\b([A-Z]+)\((0x\w+), (0x\w+), (0x\w+|null), ([\d.]+)f\)', src):
        out[n.lower()] = (int(a, 16), int(b, 16), None if g == "null" else int(g, 16), float(h))
    return out

def crayon(src):
    b = re.search(r'colours[^=]*=\s*(?:\[|listOf\()([^\])]*)', src).group(1)
    ink = re.search(r'(?:static let|const val) ink[^=]*=\s*0x(\w+)', src).group(1)
    return [int(x, 16) for x in re.findall(r'0x(\w+)', b)], int(ink, 16)

# ---------------------------------------------------------------- Strokes.parse (Swift semantics, Double)
def parse(src):
    out = []
    for part in [s for s in src.split("|") if s != ""]:  # Swift split omits empty subsequences
        pts = []; dot = False
        t = [x for x in part.split(" ") if x != ""]
        i = 0
        def num(k): return float(t[i + k])
        def lineTo(x, y):
            if not pts: pts.append((x, y)); return
            lx, ly = pts[-1]
            n = max(1, math.ceil(math.hypot(x - lx, y - ly) / 0.02))
            for k in range(1, n + 1):
                f = k / n; pts.append((lx + (x - lx) * f, ly + (y - ly) * f))
        def arc(cx, cy, rx, ry, a0, a1):
            sweep = (a1 - a0) * math.pi / 180
            n = max(2, math.ceil(abs(sweep) * max(rx, ry) / 0.02))
            for k in range(0, n + 1):
                a = a0 * math.pi / 180 + sweep * k / n
                x, y = cx + rx * math.cos(a), cy + ry * math.sin(a)
                if k == 0 and pts: lineTo(x, y)
                else: pts.append((x, y))
        while i < len(t):
            c = t[i]
            if c == "M": pts.append((num(1), num(2))); i += 3
            elif c == "L": lineTo(num(1), num(2)); i += 3
            elif c == "A": arc(num(1), num(2), num(3), num(3), num(4), num(5)); i += 6
            elif c == "E": arc(num(1), num(2), num(3), num(4), num(5), num(6)); i += 7
            elif c == "D": pts[:] = [(num(1), num(2))]; dot = True; i += 3
            elif c == "W":
                x0, y, x1, amp, n = num(1), num(2), num(3), num(4), num(5)
                steps = math.ceil((x1 - x0) / 0.015)
                for k in range(0, steps + 1):
                    f = k / steps
                    x, yy = x0 + (x1 - x0) * f, y - amp * math.sin(f * n * 2 * math.pi)
                    if k == 0 and pts: lineTo(x, yy)
                    else: pts.append((x, yy))
                i += 6
            elif c == "S":
                cx, cy, r, turns = num(1), num(2), num(3), num(4)
                total = turns * 2 * math.pi
                steps = math.ceil(total * r / 0.02)
                for k in range(0, steps + 1):
                    f = k / steps
                    a = -math.pi / 2 - f * total
                    rr = r * (1 - f * 0.92)
                    pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
                i += 5
            else: i += 1
        out.append((pts, dot))
    return out

# ---------------------------------------------------------------- diff + fixture
def main():
    sws, swl = open(SW_STROKES).read(), open(SW_LIB).read()
    kts, ktl = open(KT_STROKES).read(), open(KT_LIB).read()
    diffs = []
    glyphs = {}
    for name in ("lower", "upper", "digits"):
        a, b = map_literal(sws, name, "swift"), map_literal(kts, name, "kt")
        glyphs[name] = a
        if list(a) != list(b): diffs.append(f"{name}: key order/set differs {set(a) ^ set(b)}")
        for k in a:
            if a[k] != b.get(k): diffs.append(f"{name}[{k}]: swift={a[k]!r} kt={b.get(k)!r}")
    S, K = swift_lib(swl), kt_lib(ktl)
    if [p["name"] for p in S] != [p["name"] for p in K]:
        diffs.append(f"picture order: swift={[p['name'] for p in S]} kt={[p['name'] for p in K]}")
    for sp, kp in zip(S, K):
        n = sp["name"]
        for f in ("motion", "particles"):
            if sp[f] != kp[f]: diffs.append(f"{n}.{f}: swift={sp[f]} kt={kp[f]}")
        if sp["stickers"] != kp["stickers"]: diffs.append(f"{n}.stickers: swift={sp['stickers']} kt={kp['stickers']}")
        if len(sp["parts"]) != len(kp["parts"]): diffs.append(f"{n}: part count {len(sp['parts'])} vs {len(kp['parts'])}")
        for i, (a, b) in enumerate(zip(sp["parts"], kp["parts"])):
            for f in a:
                if a[f] != b[f]: diffs.append(f"{n}.parts[{i}].{f}: swift={a[f]!r} kt={b[f]!r}")
    ss, ks = swift_scene_map(swl), kt_scene_map(ktl)
    if ss != ks: diffs.append(f"scene map: swift={ss} kt={ks}")
    sl, kl = swift_looks(swl), kt_looks(ktl)
    if sl != kl: diffs.append(f"scene looks: swift={sl} kt={kl}")
    if list(sl) != list(kl): diffs.append(f"scene enum order: {list(sl)} vs {list(kl)}")
    sc, kc = crayon(swl), crayon(ktl)
    if sc != kc: diffs.append(f"crayon: swift={sc} kt={kc}")
    sC, kC = consts(swl), consts(ktl)
    for k, v in sC.items():
        if k in kC and kC[k] != v: diffs.append(f"const {k}: {v:x} vs {kC[k]:x}")
    print(f"pictures: swift={len(S)} kt={len(K)}; parts={sum(len(p['parts']) for p in S)}; "
          f"glyphs={sum(len(v) for v in glyphs.values())}; looks={len(sl)}")
    print("DIFFS:" if diffs else "NO DIFFERENCES")
    for d in diffs: print("  " + d)

    # fixture — Swift side only
    def h(v): return "-" if v is None else f"{v:06X}"
    def f(v): return repr(float(v))
    def strokes_line(key, path):
        st = parse(path)
        enc = "|".join(("D" if dot else "L") + ":" + " ".join(f"{x:.7f},{y:.7f}" for x, y in pts) for pts, dot in st)
        return f"STROKES\t{key}\t{path}\t{enc}"
    L = []
    for name, m in glyphs.items():
        L.append(f"GLYPHSET\t{name}\t" + "\t".join(m))
        for k, v in m.items(): L.append(strokes_line(f"glyph:{k}", v))
    for k, v in sl.items():
        L.append(f"LOOK\t{k}\t{h(v[0])}\t{h(v[1])}\t{h(v[2])}\t{f(v[3])}")
    L.append("CRAYON\t" + "\t".join(h(c) for c in sc[0]) + f"\t{h(sc[1])}")
    names = [p["name"] for p in S]
    for idx, p in enumerate(S):
        n = p["name"]
        part_ = p["particles"]
        ptxt = part_ if isinstance(part_, str) else f"smoke@{f(part_[1][0])},{f(part_[1][1])}"
        nxt = names[idx + 1] if idx + 1 < len(names) else "-"
        art = "the rain" if n == "rain" else ("an " if n[0] in "aeiou" else "a ") + n
        scene = ss.get(n, ss["*"])
        L.append(f"PIC\t{n}\t{p['motion']}\t{ptxt}\t{scene}\t{nxt}\t{art}\t{len(p['parts'])}\t{len(p['stickers'])}")
        for i, s in enumerate(p["stickers"]):
            at = "-" if s[1] is None else f"{f(s[1][0])},{f(s[1][1])}"
            L.append(f"STICKER\t{n}\t{i}\t{s[0]}\t{at}\t{f(s[2])}")
        for i, a in enumerate(p["parts"]):
            w = "-" if a["wiggle"] is None else ",".join(f(x) for x in a["wiggle"])
            ar = "-" if a["area"] is None else ",".join(f(x) for x in a["area"])
            opts = "-" if a["options"] is None else "¦".join(a["options"])
            L.append(f"PART\t{n}\t{i}\t{a['kind']}\t{a['path']}\t{str(a['closed']).lower()}\t{h(a['fill'])}\t{h(a['ink'])}"
                     f"\t{w}\t{ar}\t{a['say'] or '-'}\t{opts}")
            L.append(strokes_line(f"pic:{n}:{i}", a["path"]))
            for j, o in enumerate(a["options"] or []):
                L.append(strokes_line(f"pic:{n}:{i}:opt{j}", o))
    os.makedirs(os.path.dirname(FIXTURE), exist_ok=True)
    with open(FIXTURE, "w") as fh: fh.write("# Generated from the iOS Swift by audit-draw/audit.py. Do not hand-edit.\n" + "\n".join(L) + "\n")
    print(f"fixture: {FIXTURE} ({len(L)} lines)")
    return 1 if diffs else 0

if __name__ == "__main__":
    sys.exit(main())
