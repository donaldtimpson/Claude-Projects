#!/usr/bin/env python3
"""Lesson JSON -> standalone HTML slideshow (for quick visual review as an Artifact).

Mirrors the look of generate_deck.py so the HTML preview matches the .pptx.

Usage:
    python preview.py the-verb            # writes build/the-verb.html
"""
import base64
import html
import json
import math
import re
import sys
from pathlib import Path

from themes import THEMES, get_theme
from lesson_order import numbered_stem
from shared import expand

REPO_ROOT = Path(__file__).resolve().parents[3]


def font_stack(name):
    if name == "Georgia":
        return "Georgia, 'Times New Roman', serif"
    return f"'{name}', Georgia, serif"


def font_faces(theme):
    """Inline the theme's .ttf files as @font-face data URIs (CSP blocks CDNs)."""
    out = []
    for family, relpath in (theme.get("fonts") or {}).items():
        data = (REPO_ROOT / relpath).read_bytes()
        b64 = base64.b64encode(data).decode()
        out.append(
            f"@font-face{{font-family:'{family}';font-weight:400 700;font-display:swap;"
            f"src:url(data:font/ttf;base64,{b64}) format('truetype');}}")
    return "".join(out)


def root_vars(theme):
    return (":root{"
            f"--paper:#{theme['paper']}; --ink:#{theme['ink']}; --accent:#{theme['accent']};"
            f"--muted:#{theme['muted']}; --rule:#{theme['rule']}; --answer:#{theme['answer']};"
            f"--diagram:#{theme['diagram']}; --body-bg:#{theme['body_bg']};"
            f"--head-font:{font_stack(theme.get('head_font', 'Georgia'))};"
            f"--body-font:{font_stack(theme.get('body_font', 'Georgia'))};}}")


CSS_BODY = """
* { box-sizing: border-box; }
body { margin:0; background:var(--body-bg); font-family: var(--body-font);
       color:var(--ink); padding:24px; }
.deck { max-width: 960px; margin: 0 auto; }
.slide {
  position: relative; background: var(--paper); aspect-ratio: 16/9;
  border: 1px solid var(--rule); border-radius: 4px; margin-bottom: 22px;
  padding: 52px 64px; box-shadow: 0 2px 10px rgba(0,0,0,.08); overflow: hidden;
}
.slide .foot { position:absolute; left:64px; bottom:22px; font-size:12px;
               font-style:italic; color:var(--muted); }
/* thick-then-thin letterpress rule */
.dbl { border:0; height:0; margin: 0 0 26px;
       border-top: 3px solid var(--accent); box-shadow: 0 4px 0 -3px var(--rule); }
.h { color: var(--accent); font-family: var(--head-font); font-weight: 700; font-size: 34px; margin: 0 0 10px; }
.title-slide { display:flex; flex-direction:column; align-items:center;
               justify-content:center; text-align:center; }
.title-slide .eyebrow { color: var(--muted); font-family: var(--head-font); font-weight:700;
       font-size: 15px; letter-spacing: .28em; text-transform: uppercase; margin: 0 0 8px; }
.title-slide .t { color: var(--accent); font-family: var(--head-font); font-weight:700;
       font-size: 60px; margin: 8px 0; }
.title-slide .st { color: var(--muted); font-style: italic; font-size: 22px; margin-top: 16px; }
.title-slide .dbl { width: 320px; margin: 10px 0; }
.title-slide .motto { color: var(--accent); font-style: italic; font-size: 19px;
       letter-spacing: .03em; margin-top: 16px; }
.defn { font-style: italic; font-size: 30px; line-height: 1.3; margin: 4px 0 18px; }
.exlabel { color: var(--accent); font-weight:700; font-size: 15px; margin: 0 0 8px;
           letter-spacing: .18em; text-transform: uppercase; }
ul.b { list-style: none; padding: 0; margin: 0; }
ul.b li { font-size: 24px; line-height: 1.4; margin-bottom: 12px; padding-left: 26px;
          position: relative; }
ul.b li:before { content: "•"; color: var(--accent); font-weight: 700;
                 position: absolute; left: 0; }
.ex li { font-size: 22px; line-height: 1.3; margin-bottom: 6px; }
/* practice items: numbered, no bullet; sizes match the .pptx (22pt items, 20pt answers) */
ul.nb li { font-size: 22px; line-height: 1.3; margin-bottom: 10px; padding-left: 0; }
ul.nb li:before { content: none; }
ul.nb.dense li { margin-bottom: 4px; }   /* a long list of single words (> 12 items) */
.instr { color: var(--muted); font-style: italic; font-size: 18px; margin: 0 0 20px; }
.ansline { color: var(--answer); font-weight: 700; font-size: 20px; line-height: 1.25; margin-top: 2px; padding-left: 22px; }
.qans { color: var(--answer); font-weight: 700; font-size: 20px; margin-left: 4px; }
.ansinline { color: var(--answer); font-weight: 700; margin-left: 6px; }
.anskey { position: absolute; top: 22px; right: 64px; color: var(--accent);
          font-weight: 700; font-size: 14px; letter-spacing: .18em;
          text-transform: uppercase; }
.diagrows { }
strong.hl { color: var(--accent); }
.diagrows li { margin-bottom: 16px; display: flex; align-items: center; gap: 14px; }
svg.diag { display: block; }
svg.diag text { font-family: var(--body-font); font-size: 18px; fill: var(--diagram); }
svg.diag line { stroke: var(--diagram); stroke-width: 1.6; }
svg.diag text.prep { font-size: 16px; }
.cols { display: grid; grid-template-columns: 1fr 1fr; gap: 12px 28px; }
ol.q { padding-left: 0; list-style: none; counter-reset: q; }
ol.q li { counter-increment: q; font-size: 24px; line-height: 1.4; margin-bottom: 14px;
          padding-left: 34px; position: relative; }
ol.q li:before { content: counter(q) "."; color: var(--accent); font-weight: 700;
                 position: absolute; left: 0; }
ol.q.tight li { font-size: 22px; line-height: 1.2; margin-bottom: 5px; }
.lframe { position:absolute; border:1.25px solid var(--muted); }
.litem { position:absolute; font-style:italic; font-size:17px; line-height:1.45; padding-top:3px; }
.lstamp { position:absolute; width:54px; height:61px; border:1px solid var(--accent); color:var(--muted);
  font-size:10px; font-weight:700; display:flex; align-items:center; justify-content:center; }
.llabel { position:absolute; color:var(--accent); font-weight:700; font-size:13px; letter-spacing:.06em;
  text-transform:uppercase; padding-top:6px; }
.gtable { width:100%; border-collapse:collapse; margin-top:4px; font-size:22px; }
.gtable th { color:var(--accent); font-weight:700; text-align:left; font-size:14px; letter-spacing:.08em;
  text-transform:uppercase; padding:4px 12px 6px 0; border-bottom:2px solid var(--muted); }
.gtable td { padding:5px 12px 5px 0; }
.gtable tr.grp td { border-top:1.5px solid color-mix(in srgb, var(--muted) 60%, transparent); }
.gtable td.glabel { color:var(--accent); font-family:var(--head-font); font-weight:700; font-size:23px; }
.gtable td:nth-child(2) { color:var(--muted); font-style:italic; font-size:18px; }
.gtable { table-layout:fixed; }
.gtable.nosub td:nth-child(2) { color:inherit; font-style:normal; font-size:inherit; }
.ctable { width:100%; border-collapse:collapse; margin-top:6px; }
.ctable td { border-bottom:1px solid var(--rule); padding:16px 0; vertical-align:top; }
.ctable tr:last-child td { border-bottom:0; }
.ctable.dense td { padding:6px 0; }
.ctable td.tlabel { width:24%; color:var(--accent); font-family:var(--head-font);
                    font-weight:700; font-size:28px; padding-right:20px; }
.ctable td.tdesc { font-size:22px; line-height:1.35; }
.ctable .tex { color:var(--muted); font-style:italic; font-size:17px; margin-top:5px; }
/* one shared diagram column, so every row's note starts at the same x */
.arows { display:grid; grid-template-columns:minmax(390px, auto) 1fr; gap:22px 32px;
         align-items:center; margin-top:10px; }
.arow { display:contents; }
.anote { font-size:19px; line-height:1.4; }
.arows.multi .anote { font-size:16px; line-height:1.35; }
.anote .asent { color:var(--accent); font-weight:700; margin-bottom:5px; }
/* a diagram too wide to share the row: the note goes beneath it */
.arows.wide { grid-template-columns:1fr; gap:14px; }
.arows.wide .adiag svg { max-width:100%; max-height:270px; height:auto; }
.arows.wide .anote { font-size:15.5px; line-height:1.35; }
.anote .asent.big { font-size:20px; }
.pintro { text-align:center; font-style:italic; font-size:24px; margin:0 0 14px; }
.pgrid { display:grid; grid-template-columns:repeat(4, 1fr); gap:18px 24px; }
.pcard { border-top:2px solid var(--accent); padding-top:10px; display:flex; flex-direction:column; }
.pcard .pl { color:var(--accent); font-family:var(--head-font); font-weight:700; font-size:25px; }
.pcard .pt { font-size:17px; line-height:1.3; margin-top:5px; min-height:66px; }
.pcard .pe { color:var(--answer); font-weight:700; font-style:italic; font-size:20px; margin-top:6px; white-space:nowrap; }
.pnote { font-size:17px; margin-top:10px; }
.ptable { border-collapse:collapse; margin-top:10px; font-size:20px; width:100%; }
.ptable th { color:var(--accent); font-weight:700; text-align:left; font-size:15px;
             letter-spacing:.08em; text-transform:uppercase; padding:4px 14px 6px 0;
             border-bottom:1.5px solid var(--muted); }
.ptable.tight { font-size:18px; } .ptable.tight td { padding:4px 12px 4px 0; }
.ptable td { padding:7px 14px 7px 0; border-bottom:1px solid color-mix(in srgb, var(--muted) 35%, transparent); }
.ptable td:first-child { color:var(--accent); font-weight:700; }
"""


_BRAND = {"eyebrow": "", "motto": ""}


def esc(s):
    return html.escape(str(s))


_STRONG = re.compile(r"\*\*([^*]+)\*\*")
_EMPH = re.compile(r"\*([^*]+)\*")


def fmt(s):
    """Escape, then render **word** spans as accent bold (the word an example is
    showing) and *word* spans as <em> — the house use-mention rule (a word
    referred to as a word is wrapped in *asterisks* in the lesson JSON)."""
    s = _STRONG.sub(r'<strong class="hl">\1</strong>', esc(s))
    return _EMPH.sub(r"<em>\1</em>", s)


def _mlist(m):
    """Normalize a modifier field (None | str | list) to a list of words."""
    if not m:
        return []
    return [m] if isinstance(m, str) else list(m)


def _mods_svg(cx, base, words, ch, pad):
    """Slanted adjective-element modifiers beneath a word centered at cx; several
    step to the right. Returns (svg fragments, rightmost x reached)."""
    dx, dy, gap, spread = 15, 20, 6, 9
    n = len(words)
    out, wx, prev, rightmost = [], cx + dx, 0, cx
    for i, word in enumerate(words):
        wd = len(word) * ch + 2 * pad
        if i:
            wx += prev / 2 + wd / 2 + gap
        anchor = cx + (i - (n - 1) / 2) * spread   # slant tops fan under the noun
        out += [f'<line x1="{anchor:.0f}" y1="{base}" x2="{wx:.0f}" y2="{base + dy}"/>',
                f'<text x="{wx:.0f}" y="{base + dy + 17:.0f}" text-anchor="middle">{esc(word)}</text>']
        rightmost = max(rightmost, wx + wd / 2)
        prev = wd
    return out, rightmost


def _appo(a):
    """Normalize an appositive field (None | str | {"word", "mod"}) to a dict."""
    if not a:
        return None
    if isinstance(a, str):
        return {"word": a, "mod": []}
    return {"word": a["word"], "mod": _mlist(a.get("mod"))}


_CH, _PAD = 9.8, 15
_WIDE = 520   # an analysis diagram wider than this stacks above its note
# A parsing model's table (an analysis row's "parse"): Harvey's order of parsing, one column per step.
# The row's "parseAs" picks the part of speech (default noun).
PARSE_COLS = {
    "noun": ("Noun", "Class", "Gender", "Person", "Number", "Case", "Rule"),
    "pronoun": ("Pronoun", "Class", "Antecedent", "Gender", "Person", "Number", "Case", "Rule"),
    "adjective": ("Adjective", "Class", "Compared", "Degree", "Belongs to", "Rule"),
    "verb": ("Verb", "Class", "Principal parts", "Kind", "Voice", "Mode", "Tense", "Person, number", "Rule"),
    "participle": ("Participle", "Kind", "Belongs to", "Rule"),
    "adverb": ("Adverb", "Class", "Compared", "Modifies", "Rule"),
    "preposition": ("Preposition", "Object", "Relates it to", "Rule"),
    "conjunction": ("Conjunction", "Class", "Connects", "Rule"),
    "interjection": ("Interjection", "Emotion", "Rule"),
}
_LONG_NOTE, _STACK_H = 600, 230   # ...as does a long note under a diagram this short


def _w(t):
    return len(t) * _CH + 2 * _PAD



# Phrase modifiers ({"prep", "obj", "mod", "o", "omod"}) — mirrors generate_deck.py:
# preposition on a slant, object on a short line beneath; an infinitive keeps
# "to" with its verb in `obj` and omits `prep`.
_PH_DX, _PH_DY, _MOD_DX, _MOD_GAP, _MOD_LEAD = 26, 38, 15, 10, 7


def _ph_dx(m):
    """A phrase slant's run:  long enough that its preposition label (16px) fits along it."""
    need = len(m.get("prep") or "") * _CH * 0.9 + 20
    return max(_PH_DX, math.sqrt(max(0, need * need - _PH_DY * _PH_DY)))


def _is_phrase(m):
    # Any dict but a word-with-modifier (compound modifiers are tested for first).
    return isinstance(m, dict) and "word" not in m


# A word modifier that has its own modifier ({"word": "much", "mod": "so"}): the
# word on its slant, underlined, with the adverb hung beneath it on a slant.
_WM_DY = 43


def _is_wmod(m):
    return isinstance(m, dict) and "word" in m


def _wmod_geom(a, m):
    """(center of the word, right edge) for a word-with-modifier anchored at a."""
    wd = _w(m["word"])
    c = a + max(_MOD_DX, wd / 2)
    return c, max(c + wd / 2, _mods_right(c, _mlist(m.get("mod"))))


# A clause hung on a phrase's object ({"prep", "obj", "clause": {...}}): the
# clause on its own baseline below, a dashed line from its relative up to the object.
_PCL_DROP, _PCL_INSET = 80, 10


def _rel_cx(cl):
    *_, cslots, _ = _diag_parts(0, 0, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                                cl.get("smod"), cl.get("pmod"), cl.get("omod"))
    rl, rw = cslots[cl.get("rel", "s")]
    return rl + rw / 2


# A conjunctive adverb (*where*, *when*) does two jobs (Harvey §101.8): it modifies the verb of its own
# clause and joins that clause to the word the clause modifies. A clause names it as `via` (it is also
# one of the clause's `pmod`, on its usual slant): the dashed connector then drops from the modified word
# to the clause's baseline just past the verb's last letter, and hooks onto the END of the adverb's
# slant — meeting the adverb, not the verb, and passing through no word.
_VIA_GAP = 4


def _via_geom(cl, drop):
    """(x where the connector drops, end x on the adverb's slant), clause coordinates drawn from 0."""
    _, _, mods, _, cslots, _ = _diag_parts(0, 0, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                                           cl.get("smod"), cl.get("pmod"), cl.get("omod"))
    tag = f">{esc(cl['via'])}</text>"
    end = next(float(re.search(r'\bx="(-?[\d.]+)"', fr).group(1)) for fr in mods if fr.endswith(tag))
    pl, pw = cslots["p"]
    cross = max(pl + pw / 2 + len(cl.get("p", "")) * _CH / 2 + _VIA_GAP, end)
    return cross, end


def _clause_w(cl):
    return _diag_parts(0, 0, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                       cl.get("smod"), cl.get("pmod"), cl.get("omod"))[3]


def _mods_right(cx, words):
    wx, prev, right = cx + _MOD_DX, 0, cx
    for i, word in enumerate(words):
        wd = _w(word)
        if i:
            wx += prev / 2 + wd / 2 + 6
        right = max(right, wx + wd / 2)
        prev = wd
    return right


def _mod_plan(items):
    """Left-to-right layout of a slot's modifiers when any is a phrase.
    Returns ([(item, anchor offset)], span)."""
    plan, a = [], _MOD_LEAD
    for m in items:
        plan.append((m, a))
        if _is_comp(m):
            end = _cmod_geom(a, m)[1]
        elif _is_wmod(m):
            end = _wmod_geom(a, m)[1]
        elif _is_phrase(m):
            hx, wobj = a + _ph_dx(m), _w(m["obj"])
            end = hx + wobj + (_w(m["o"]) if m.get("o") else 0)
            end = max(end, _mods_right(hx + wobj / 2, _mlist(m.get("mod"))))
            if m.get("o"):
                end = max(end, _mods_right(hx + wobj + _w(m["o"]) / 2, _mlist(m.get("omod"))))
            if m.get("clause"):
                cl = m["clause"]
                end = max(end, hx + _PCL_INSET - _rel_cx(cl) + _clause_w(cl))
        else:
            wd = _w(m)
            end = a + max(_MOD_DX, wd / 2) + wd / 2
        a = end + _MOD_GAP
    return plan, a


# Compound elements ({"parts", "conj"}) — mirrors generate_deck.py: a fork on the
# baseline for a subject, predicate, or object; one slant per part, the ends
# joined by a dashed line, for a modifier. The conjunction sits between the
# last two parts.
_FG, _FDX, _FSTUB = 56, 20, 10


def _is_comp(x):
    return isinstance(x, dict) and "parts" in x


# A noun clause used as a subject or object ({"clause": {...}, "link": "that"})
# stands on a pedestal — mirrors generate_deck.py: its own baseline raised above
# the slot, a stilt down to the main line, Harvey's "(that)" written before it.
_PED = 64


def _is_ncl(x):
    return isinstance(x, dict) and "clause" in x


def _ncl_link(x):
    return f"({x['link']})" if x.get("link") else ""


def _ncl_core_w(cl):
    return _diag_parts(0, 0, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                       cl.get("smod"), cl.get("pmod"), cl.get("omod"))[3]


def _ncl_w(x):
    lk = _ncl_link(x)
    return (_w(lk) if lk else 0) + _ncl_core_w(x["clause"]) + 8


def _up(word):
    return _PED + 8 if _is_ncl(word) else _reach(word)


def _stilt_x(cl):
    """Where the pedestal's stilt leaves the clause, relative to its left: the middle,
    unless phrases hang under the predicate or object there — then under a bare subject."""
    if any(_is_phrase(m) for k in ("pmod", "omod") for m in _mlist(cl.get(k))) and not cl.get("smod"):
        return _wslot(cl["s"], None) / 2
    return _ncl_core_w(cl) / 2


def _ncl_svg(left, width, base, x):
    cl = x["clause"]
    lk = _ncl_link(x)
    lw = _w(lk) if lk else 0
    cbase = base - _PED
    l, t, m, *_ = _diag_parts(left + lw, cbase, cl["s"], cl.get("p", ""), cl.get("o"),
                              cl.get("c"), cl.get("smod"), cl.get("pmod"), cl.get("omod"))
    sx = left + lw + _stilt_x(cl)
    l = l + m + [f'<line x1="{sx:.0f}" y1="{cbase}" x2="{sx:.0f}" y2="{base}"/>']
    if lk:
        t = t + [f'<text x="{left + lw/2:.0f}" y="{cbase - 7}" text-anchor="middle">{esc(lk)}</text>']
    return l, t


def _ww(word):
    if _is_ncl(word):
        return _ncl_w(word)
    if _is_comp(word):
        # The fork is wide enough for its parts and for the conjunction written inside it.
        return 2 * (_FSTUB + _FDX) + max(max(_w(p) for p in word["parts"]), _w(word.get("conj", "and")) + 12)
    return _w(word)


def _reach(word):
    return (len(word["parts"]) - 1) / 2 * _FG if _is_comp(word) else 0


def _slot_word_svg(left, width, base, word):
    """(lines, texts) for a slot's word, its fork when compound, or its pedestal
    when a noun clause."""
    if _is_ncl(word):
        return _ncl_svg(left, width, base, word)
    if not _is_comp(word):
        # A slot stretched to seat its phrases keeps the word at the line's start.
        cx = left + min(width, _w(word)) / 2
        return [], [f'<text x="{cx:.0f}" y="{base - 7}" text-anchor="middle">{esc(word)}</text>']
    stem = max(0, width - _ww(word))     # the fork starts after any stem
    left, width = left + stem, width - stem
    parts = word["parts"]
    n = len(parts)
    ys = [base + (i - (n - 1) / 2) * _FG for i in range(n)]
    l1, r2 = left + _FSTUB, left + width - _FSTUB
    l2, r1 = l1 + _FDX, r2 - _FDX
    lines, texts = [], []
    for part, y in zip(parts, ys):
        lines += [f'<line x1="{l1:.0f}" y1="{base}" x2="{l2:.0f}" y2="{y:.0f}"/>',
                  f'<line x1="{l2:.0f}" y1="{y:.0f}" x2="{r1:.0f}" y2="{y:.0f}"/>',
                  f'<line x1="{r1:.0f}" y1="{y:.0f}" x2="{r2:.0f}" y2="{base}"/>']
        texts.append(f'<text x="{(l2 + r1)/2:.0f}" y="{y - 7:.0f}" text-anchor="middle">{esc(part)}</text>')
    xd = l2 + 5
    lines.append(f'<line x1="{xd:.0f}" y1="{ys[0]:.0f}" x2="{xd:.0f}" y2="{ys[-1]:.0f}" stroke-dasharray="5 4"/>')
    texts.append(f'<text x="{xd + 5:.0f}" y="{ys[-2] + 24:.0f}" text-anchor="start">{esc(word.get("conj", "and"))}</text>')
    return lines, texts


def _baseline_svg(base, left, xend, slots):
    """Baseline from left to xend, open across the inside of each fork."""
    out, x = [], left
    for sl, sw, word in sorted(slots, key=lambda t: t[0]):
        if _is_comp(word):
            stem = max(0, sw - _ww(word))
            out.append(f'<line x1="{x:.0f}" y1="{base}" x2="{sl + stem + _FSTUB:.0f}" y2="{base}"/>')
            x = sl + sw - _FSTUB
    out.append(f'<line x1="{x:.0f}" y1="{base}" x2="{xend:.0f}" y2="{base}"/>')
    return out


def _cmod_geom(a, m):
    parts = m["parts"]
    wcj = _w(m.get("conj", "and"))
    out, edge = [], None
    for i, p in enumerate(parts):
        wd = _w(p)
        c = a + max(_MOD_DX, wd / 2) if edge is None else edge + wd / 2
        out.append((c - max(_MOD_DX, wd / 2), c, wd))
        gap = wcj - _PAD if i == len(parts) - 2 else 6
        edge = c + wd / 2 + gap
    return out, out[-1][1] + out[-1][2] / 2


def _cmod_svg(a, base, m):
    geom, right = _cmod_geom(a, m)
    out = []
    for part, (x, c, wd) in zip(m["parts"], geom):
        out += [f'<line x1="{x:.0f}" y1="{base}" x2="{c:.0f}" y2="{base + 20}"/>',
                f'<text x="{c:.0f}" y="{base + 37}" text-anchor="middle">{esc(part)}</text>']
    for (_, c1, _), (_, c2, _) in zip(geom, geom[1:]):
        out.append(f'<line x1="{c1:.0f}" y1="{base + 20}" x2="{c2:.0f}" y2="{base + 20}" stroke-dasharray="5 4"/>')
    (_, c1, w1), (_, c2, w2) = geom[-2], geom[-1]
    mid = ((c1 + w1 / 2) + (c2 - w2 / 2)) / 2
    out.append(f'<text x="{mid:.0f}" y="{base + 37}" text-anchor="middle">{esc(m.get("conj", "and"))}</text>')
    return out, right


_STEM_CX = 9   # where a compound slot's word modifiers hang on its stem


def _stem_w(ms):
    return _mods_right(_STEM_CX, ms) + _MOD_GAP


def _wslot(word, mods, plan=False):
    ms = _mlist(mods)
    w = _ww(word)
    if _is_comp(word) and ms and all(isinstance(m, str) for m in ms):
        return w + _stem_w(ms)   # a stem before the fork to hang its modifiers
    if plan or any(isinstance(m, dict) for m in ms):
        w = max(w, _mod_plan(ms)[1])
    return w


def _plan_pmods(o, pmod, omod=None):
    """A predicate with an object lays out two or more word modifiers left to
    right, so they don't step under the object's own."""
    ms = _mlist(pmod)
    return bool(o) and bool(ms) and all(isinstance(m, str) for m in ms) and (
        len(ms) > 1 or any(isinstance(m, dict) for m in _mlist(omod)))


def _slot_mods_svg(left, width, base, mods, word=None, plan=False):
    """A slot's modifiers: centered under the word when all are single words,
    laid out left to right when a phrase is among them.
    Returns (fragments, rightmost x, lowest y)."""
    ms = _mlist(mods)
    if not ms:
        return [], left, base
    if _is_comp(word) and all(isinstance(m, str) for m in ms):
        frag, r = _mods_svg(left + _STEM_CX, base, ms, _CH, _PAD)   # on the stem
        return frag, r, base + 34
    if not plan and not any(isinstance(m, dict) for m in ms):
        frag, r = _mods_svg(left + width / 2, base, ms, _CH, _PAD)
        return frag, r, base + 34   # keeps word-only diagrams at their old height
    out, right, low = [], left, base
    for m, off in _mod_plan(ms)[0]:
        a = left + off
        if _is_comp(m):
            frag, r = _cmod_svg(a, base, m)
            out += frag
            right, low = max(right, r), max(low, base + 37)
            continue
        if _is_wmod(m):
            wd = _w(m["word"])
            c, r = _wmod_geom(a, m)
            ub = base + _WM_DY
            frag, _ = _mods_svg(c, ub, _mlist(m.get("mod")), _CH, _PAD)
            out += [f'<line x1="{a:.0f}" y1="{base}" x2="{c:.0f}" y2="{base + 20}"/>',
                    f'<text x="{c:.0f}" y="{base + 37}" text-anchor="middle">{esc(m["word"])}</text>',
                    f'<line x1="{c - wd/2 + 6:.0f}" y1="{ub}" x2="{c + wd/2 - 6:.0f}" y2="{ub}"/>', *frag]
            right, low = max(right, r), max(low, ub + 37)
            continue
        if not _is_phrase(m):
            wd = _w(m)
            c = a + max(_MOD_DX, wd / 2)
            out += [f'<line x1="{a:.0f}" y1="{base}" x2="{c:.0f}" y2="{base + 20}"/>',
                    f'<text x="{c:.0f}" y="{base + 37}" text-anchor="middle">{esc(m)}</text>']
            right, low = max(right, c + wd / 2), max(low, base + 37)
            continue
        hx, hy = a + _ph_dx(m), base + _PH_DY
        wobj = _w(m["obj"])
        wo = _w(m["o"]) if m.get("o") else 0
        out += [f'<line x1="{a:.0f}" y1="{base}" x2="{hx:.0f}" y2="{hy}"/>',
                f'<line x1="{hx:.0f}" y1="{hy}" x2="{hx + wobj + wo:.0f}" y2="{hy}"/>',
                f'<text x="{hx + wobj/2:.0f}" y="{hy - 7}" text-anchor="middle">{esc(m["obj"])}</text>']
        right, low = max(right, hx + wobj + wo), max(low, hy + 4)
        if m.get("o"):
            out += [f'<line x1="{hx + wobj:.0f}" y1="{hy - 22}" x2="{hx + wobj:.0f}" y2="{hy}"/>',
                    f'<text x="{hx + wobj + wo/2:.0f}" y="{hy - 7}" text-anchor="middle">{esc(m["o"])}</text>']
            if m.get("omod"):
                frag, r = _mods_svg(hx + wobj + wo / 2, hy, _mlist(m["omod"]), _CH, _PAD)
                out += frag
                right, low = max(right, r), max(low, hy + 37)
        if m.get("mod"):
            frag, r = _mods_svg(hx + wobj / 2, hy, _mlist(m["mod"]), _CH, _PAD)
            out += frag
            right, low = max(right, r), max(low, hy + 37)
        if m.get("clause"):
            cl = m["clause"]
            anchor, cbase = hx + _PCL_INSET, hy + _PCL_DROP
            l2, t2, m2, r2, _, hm2 = _diag_parts(
                anchor - _rel_cx(cl), cbase, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                cl.get("smod"), cl.get("pmod"), cl.get("omod"))
            out += l2 + m2 + t2 + [f'<line x1="{anchor:.0f}" y1="{hy}" x2="{anchor:.0f}" '
                                   f'y2="{cbase - 22}" stroke-dasharray="5 4"/>']
            right, low = max(right, r2), max(low, cbase + (hm2 + 6 if hm2 else 16))
        if m.get("prep"):
            # The preposition written along its slant, just above-right of the line.
            ang = math.atan2(_PH_DY, hx - a)
            mx = (a + hx) / 2 + math.sin(ang) * 4
            my = (base + hy) / 2 - math.cos(ang) * 4
            out.append(f'<text class="prep" x="{mx:.1f}" y="{my:.1f}" text-anchor="middle" '
                       f'transform="rotate({math.degrees(ang):.1f} {mx:.1f} {my:.1f})">'
                       f'{esc(m["prep"])}</text>')
    return out, right, low

def _overhang(ws, smod, pmod):
    """Room after the subject when its word modifiers step right past it and
    the predicate's modifiers are laid out from the predicate's left edge."""
    sm, pm = _mlist(smod), _mlist(pmod)
    if not sm or any(isinstance(m, dict) for m in sm):
        return 0
    # Three or more stepped modifiers run well under the predicate:  seat them all.
    if len(sm) < 3 and not any(isinstance(m, dict) for m in pm):
        return 0
    return max(0, _mods_right(ws / 2, sm) + _MOD_GAP - ws)


def _appos(a):
    """Normalize an object-appositive field (None | str | dict | list) to a list of dicts."""
    if not a:
        return []
    return [_appo(x) for x in (a if isinstance(a, list) else [a])]


def _diag_parts(x0, base, s, p, o=None, c=None, smod=None, pmod=None, omod=None,
                sappo=None, oappo=None):
    """One baseline's SVG fragments, drawn from x0 at baseline y `base`.
    Returns (lines, texts, mods, right edge, {slot: (left, width)}, depth of the
    modifiers below the baseline — 0 when there are none)."""
    topln, below, texty = base - 24, 13, base - 7
    ap = _appo(sappo)
    ws = _wslot(s, smod)
    appo_text = f"({ap['word']})" if ap else ""
    wappo = _w(appo_text) if ap else 0
    sreg = ws + (wappo if ap else _overhang(ws, smod, pmod))   # subject word + any appositive

    lines, texts, mods = [], [], []
    right = x0
    low = base
    slots = {"s": (x0, ws)}

    def add_mods(left, width, words, word=None, plan=False):
        nonlocal right, low
        frag, rmost, lo = _slot_mods_svg(left, width, base, words, word, plan)
        mods.extend(frag)
        right, low = max(right, rmost), max(low, lo)

    l, tx = _slot_word_svg(x0, ws, base, s)
    lines += l
    texts += tx
    add_mods(x0, ws, smod, s)
    if ap:
        texts.append(f'<text x="{x0 + ws + wappo/2:.0f}" y="{texty}" text-anchor="middle">{esc(appo_text)}</text>')
        add_mods(x0 + ws, wappo, ap["mod"])

    if c:
        # Harvey: "Iron | is : heavy" — the copula is set off, not folded into the predicate.
        wc, wp = _w(c), _wslot(p, pmod)
        total = sreg + wc + wp
        x1, x2 = x0 + sreg, x0 + sreg + wc
        lines += _baseline_svg(base, x0, x0 + total, [(x0, ws, s), (x2, wp, p)])
        lines += [f'<line x1="{x1:.0f}" y1="{topln}" x2="{x1:.0f}" y2="{base + below}"/>',
                  f'<line x1="{x2:.0f}" y1="{topln}" x2="{x2:.0f}" y2="{base}"/>']
        texts.append(f'<text x="{x1 + wc/2:.0f}" y="{texty}" text-anchor="middle">{esc(c)}</text>')
        l, tx = _slot_word_svg(x2, wp, base, p)
        lines += l
        texts += tx
        add_mods(x2, wp, pmod, p)
        slots.update(c=(x1, wc), p=(x2, wp))
    else:
        pplan = _plan_pmods(o, pmod, omod)
        wp = _wslot(p, pmod, pplan)
        wo = _wslot(o, omod) if o else 0
        oaps = _appos(oappo) if o else []
        oap_w = [_w(f"({a['word']})") for a in oaps]
        total = sreg + wp + wo + sum(oap_w)
        x1, x2 = x0 + sreg, x0 + sreg + wp
        lines += _baseline_svg(base, x0, x0 + total,
                               [(x0, ws, s), (x1, wp, p)] + ([(x2, wo, o)] if o else []))
        lines.append(f'<line x1="{x1:.0f}" y1="{topln}" x2="{x1:.0f}" y2="{base + below}"/>')
        l, tx = _slot_word_svg(x1, wp, base, p)
        lines += l
        texts += tx
        add_mods(x1, wp, pmod, p, pplan)
        slots["p"] = (x1, wp)
        if o:
            lines.append(f'<line x1="{x2:.0f}" y1="{topln}" x2="{x2:.0f}" y2="{base}"/>')
            l, tx = _slot_word_svg(x2, wo, base, o)
            lines += l
            texts += tx
            add_mods(x2, wo, omod, o)
            slots["o"] = (x2, wo)
            # Appositives of the object, each in parentheses after it, with its own modifier.
            xa = x2 + wo
            for a, wa in zip(oaps, oap_w):
                texts.append(f'<text x="{xa + wa/2:.0f}" y="{texty}" text-anchor="middle">{esc("(" + a["word"] + ")")}</text>')
                add_mods(xa, wa, a["mod"])
                xa += wa

    right = max(right, x0 + total)
    return lines, texts, mods, right, slots, (low - base if mods else 0)


def diagram_svg(s, p, o=None, c=None, smod=None, pmod=None, omod=None, sappo=None,
                sclause=None, pclause=None, oclause=None, meta=False, oappo=None):
    """Reed-Kellogg baseline: subject | predicate | object, or Harvey's copular
    form subject | copula : predicate when `c` is given. `smod`/`pmod`/`omod`
    hang adjective-element modifiers (articles, adjectives, possessives,
    demonstratives) on slants beneath the subject, predicate-noun, or object —
    each a word or a list. `sappo` sets an appositive, drawn in parentheses on
    the baseline beside the subject (modern Reed-Kellogg), with its own modifier
    on a slant; `oappo` does the same after the object (a list sets several, as
"all (mind) (will)"). `sclause`/`pclause`/`oclause` hang a relative clause on its own
    baseline beneath that slot, a dashed line running from the relative pronoun
    (the clause slot named by "rel") up to its antecedent. An adverbial clause
    names the slot it modifies as "rel" and may set `link`, the connective
    written beside the dashed line (a true conjunction: *if*, *though*), or
    `via`, a conjunctive adverb among its own `pmod` (*where*, *when*) that the
    dashed line hooks onto (see _via_geom)."""
    reach = max(_reach(w) for w in (s, p, o))
    base = 30 + max(_up(w) for w in (s, p, o))
    drop, inset = 80, 10          # clause baseline below the main one; connector inset
    if any(_is_phrase(m) for ms in (smod, pmod, omod) for m in _mlist(ms)):
        drop += 36                # clear the main line's phrases
    clauses = {"s": sclause, "p": pclause, "o": oclause}

    def rel_cx(cl):
        return _via_geom(cl, drop)[0] if cl.get("via") else _rel_cx(cl)

    # Shift the main line right so each clause's relative sits straight beneath
    # its antecedent's left end (the clause may reach left of the main line).
    *_, slots0, _ = _diag_parts(0, base, s, p, o, c, smod, pmod, omod, sappo, oappo)
    shift = max([0] + [rel_cx(cl) - (slots0[k][0] + inset)
                       for k, cl in clauses.items() if cl and k in slots0])
    lines, texts, mods, right, slots, has_mods = _diag_parts(
        shift, base, s, p, o, c, smod, pmod, omod, sappo, oappo)
    bottom = max(70, base + has_mods + 6) if has_mods else 46
    if reach:
        bottom = max(bottom, base + reach + 10)
    bottom = max(bottom, base + 16)   # a pedestal clause raises the main line
    for key, cl in clauses.items():
        if not cl or key not in slots:
            continue
        anchor = slots[key][0] + inset
        cl_left = anchor - rel_cx(cl)
        cbase = base + drop
        l2, t2, m2, r2, _, hm2 = _diag_parts(
            cl_left, cbase, cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
            cl.get("smod"), cl.get("pmod"), cl.get("omod"))
        if cl.get("via"):
            end = cl_left + _via_geom(cl, drop)[1]
            lines += l2 + [f'<line x1="{anchor:.0f}" y1="{base}" x2="{anchor:.0f}" y2="{cbase}" stroke-dasharray="5 4"/>',
                           f'<line x1="{anchor:.0f}" y1="{cbase}" x2="{end:.0f}" y2="{cbase + 20}" stroke-dasharray="3 3"/>']
        else:
            lines += l2 + [f'<line x1="{anchor:.0f}" y1="{base}" x2="{anchor:.0f}" '
                           f'y2="{cbase - 22}" stroke-dasharray="5 4"/>']
        texts += t2
        if cl.get("link"):
            # A connective (e.g. the *if* of an adverbial clause) written on the connector,
            # on its left when the slot's own modifiers hang to the right.
            ly = base + (drop - 22) / 2 + 8
            if _mlist({"s": smod, "p": pmod, "o": omod}[key]):
                texts.append(f'<text x="{anchor - 6:.0f}" y="{ly:.0f}" text-anchor="end">{esc(cl["link"])}</text>')
            else:
                texts.append(f'<text x="{anchor + 6:.0f}" y="{ly:.0f}" text-anchor="start">{esc(cl["link"])}</text>')
                r2 = max(r2, anchor + 6 + _w(cl["link"]))
        mods += m2
        right = max(right, r2)
        bottom = max(bottom, cbase + (max(40, hm2 + 6) if hm2 else 16))
    minx = -6 if (mods or bottom > 70) else 0
    width = right + (6 if minx else 0) - minx
    if meta:
        # The subject-predicate divider, for lining up a compound sentence's members.
        div = slots["c" if c else "p"][0]
        return {"inner": "".join([*lines, *mods, *texts]), "minx": minx, "width": width,
                "height": bottom, "div": div, "base": base}
    return "".join([
        f'<svg class="diag" width="{width:.0f}" height="{bottom}" '
        f'viewBox="{minx:.0f} 0 {width:.0f} {bottom}" xmlns="http://www.w3.org/2000/svg">',
        *lines, *mods, *texts, '</svg>'])


def _row_svg(r, meta=False):
    d = diagram_svg(r["s"], r.get("p", ""), r.get("o"), r.get("c"),
                    smod=r.get("smod"), pmod=r.get("pmod"), omod=r.get("omod"),
                    sappo=r.get("sappo"), sclause=r.get("sclause"),
                    pclause=r.get("pclause"), oclause=r.get("oclause"), meta=True,
                    oappo=r.get("oappo"))
    if r.get("interj"):
        # Harvey: placed "before and a little above the first words in a diagram."
        rise, wi = 24, _w(r["interj"])
        x0, y = d["minx"] - wi - 6, d["base"]
        d["inner"] = (f'<line x1="{x0:.0f}" y1="{y}" x2="{x0 + wi:.0f}" y2="{y}"/>'
                      f'<text x="{x0 + wi/2:.0f}" y="{y - 7}" text-anchor="middle">{esc(r["interj"])}</text>'
                      f'<g transform="translate(0,{rise})">{d["inner"]}</g>')
        d.update(minx=x0, width=d["width"] + wi + 6, height=d["height"] + rise,
                 base=d["base"] + rise)
    if meta:
        return d
    return (f'<svg class="diag" width="{d["width"]:.0f}" height="{d["height"]}" '
            f'viewBox="{d["minx"]:.0f} 0 {d["width"]:.0f} {d["height"]}" '
            f'xmlns="http://www.w3.org/2000/svg">{d["inner"]}</svg>')


def members_svg(r):
    """A compound sentence: each member on its own baseline, the dividers lined
    up and joined by a dashed line with the connective beside it."""
    ms = [_row_svg(m, meta=True) for m in r["members"]]
    d = max(m["div"] - m["minx"] for m in ms)
    width = max(d - (m["div"] - m["minx"]) + m["width"] for m in ms)
    out, y, bases = [], 0, []
    for m in ms:
        x = d - (m["div"] - m["minx"])
        out.append(f'<svg x="{x:.0f}" y="{y}" width="{m["width"]:.0f}" height="{m["height"]}" '
                   f'viewBox="{m["minx"]:.0f} 0 {m["width"]:.0f} {m["height"]}">{m["inner"]}</svg>')
        bases.append(y + m["base"])
        y += m["height"] + 24
    cj = esc(r.get("conj", "and"))
    for b1, b2 in zip(bases, bases[1:]):
        out.append(f'<line x1="{d:.0f}" y1="{b1 + 13}" x2="{d:.0f}" y2="{b2 - 24}" stroke-dasharray="5 4"/>')
        out.append(f'<text x="{d - 6:.0f}" y="{b2 - 34}" text-anchor="end">{cj}</text>')
    h = y - 24
    return (f'<svg class="diag" width="{width:.0f}" height="{h}" viewBox="0 0 {width:.0f} {h}" '
            f'xmlns="http://www.w3.org/2000/svg">{"".join(out)}</svg>')


def render(slide, source, show_answers=False):
    t = slide["type"]
    # The source line sits on the title slide only; on every slide after, it is clutter.
    foot = f'<div class="foot">{esc(source)}</div>' if t == "title" else ""
    if t == "title":
        st = f'<div class="st">{esc(slide["subtitle"])}</div>' if slide.get("subtitle") else ""
        motto = f'<div class="motto">{esc(_BRAND["motto"])}</div>' if _BRAND.get("motto") else ""
        return (f'<section class="slide title-slide">'
                f'<div class="eyebrow">{esc(_BRAND["eyebrow"])}</div>'
                f'<hr class="dbl">'
                f'<h1 class="t">{esc(slide["title"])}</h1>{st}'
                f'<hr class="dbl">{motto}{foot}</section>')
    if t == "definition":
        exs = ""
        if slide.get("examples"):
            lis = "".join(f"<li>{fmt(e)}</li>" for e in slide["examples"])
            exs = f'<p class="exlabel">Examples</p><ul class="b ex">{lis}</ul>'
        return (f'<section class="slide"><h2 class="h">{esc(slide["term"])}</h2><hr class="dbl">'
                f'<div class="defn">{fmt(slide["text"])}</div>{exs}{foot}</section>')
    if t == "grid":
        cards = "".join(f'<div class="pcard"><div class="pl">{esc(c["label"])}</div>'
                        f'<div class="pt">{fmt(c["text"])}</div><div class="pe">{fmt(c["example"])}</div></div>'
                        for c in slide["cells"])
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'<p class="pintro">{fmt(slide["intro"])}</p><div class="pgrid">{cards}</div>{foot}</section>')
    if t == "concept":
        lis = "".join(f"<li>{fmt(b)}</li>" for b in slide["bullets"])
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'<ul class="b">{lis}</ul>{foot}</section>')
    if t == "practice":
        items = slide["items"]
        answers = slide.get("answers") or []
        is_diagram = bool(answers) and isinstance(answers[0], dict)
        tag = '<div class="anskey">Answer Key</div>' if show_answers else ''
        head = (f'<h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'<p class="instr">{fmt(slide["instruction"])}</p>')
        if show_answers and is_diagram:
            rows = "".join(
                f'<li><b style="color:var(--accent)">{i+1}.</b>'
                f'{diagram_svg(a["s"], a["p"], a.get("o"), a.get("c"))}</li>'
                for i, a in enumerate(answers))
            body = f'<ul class="b diagrows" style="list-style:none">{rows}</ul>'
        else:
            mid = (len(items) + 1) // 2
            inline = bool(slide.get("answerInline"))
            def col(start, chunk):
                out = ""
                for i, it in enumerate(chunk):
                    n = start + i
                    ans = ""
                    if show_answers and not is_diagram and n - 1 < len(answers):
                        if inline:
                            ans = f' <span class="ansinline">{fmt(answers[n-1])}</span>'
                        else:
                            ans = f'<div class="ansline">{fmt(answers[n-1])}</div>'
                    out += f'<li><b style="color:var(--accent)">{n}.</b> {fmt(it)}{ans}</li>'
                return out
            nb = "b nb dense" if len(items) > 12 else "b nb"
            left = f'<ul class="{nb}">{col(1, items[:mid])}</ul>'
            right = f'<ul class="{nb}">{col(mid+1, items[mid:])}</ul>'
            body = f'<div class="cols">{left}{right}</div>'
        return f'<section class="slide">{tag}{head}{body}{foot}</section>'
    if t == "analysis":
        intro = f'<p class="instr">{fmt(slide["intro"])}</p>' if slide.get("intro") else ""
        rows, wide = "", False
        for r in slide["rows"]:
            svg = members_svg(r) if r.get("members") else _row_svg(r)
            sw, sh = (float(v) for v in re.search(r'width="([\d.]+)" height="([\d.]+)"', svg).groups())
            # Too wide to share the row, or a long note beside a short diagram: stack them.
            wide = len(slide["rows"]) == 1 and (sw > _WIDE or (len(r.get("note", "")) > _LONG_NOTE
                                                              and sh <= _STACK_H))
            sent = f'<div class="asent">{fmt(r["sentence"])}</div>' if r.get("sentence") else ""
            if r.get("parse"):
                # A parsing model: the word's properties as a table beneath the diagram.
                wide = True
                sent = sent.replace('class="asent"', 'class="asent big"')
                head = "".join(f"<th>{h}</th>" for h in PARSE_COLS[r.get("parseAs", "noun")])
                body = "".join("<tr>" + "".join(f"<td>{fmt(c)}</td>" for c in row) + "</tr>"
                               for row in r["parse"])
                tight = " tight" if len(r["parse"]) > 2 and sh > 120 else ""
                note = f'<table class="ptable{tight}"><tr>{head}</tr>{body}</table>'
                if r.get("note"):
                    note += f'<div class="pnote">{fmt(r["note"])}</div>'
            else:
                note = f'<div>{fmt(r["note"])}</div>'
            rows += (f'<div class="arow"><div class="adiag">{svg}</div>'
                     f'<div class="anote">{sent}{note}</div></div>')
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'{intro}<div class="arows{" multi" if len(slide["rows"]) > 1 else ""}{" wide" if wide else ""}">'
                f'{rows}</div>{foot}</section>')
    if t == "questions":
        answers = slide.get("answers") or []
        tag = '<div class="anskey">Answer Key</div>' if show_answers else ''
        lis = ""
        for i, q in enumerate(slide["items"]):
            ans = ""
            if show_answers and i < len(answers):
                ans = f' <span class="qans">{fmt(answers[i])}</span>'
            lis += f"<li>{fmt(q)}{ans}</li>"
        qcls = "q tight" if show_answers else "q"
        return (f'<section class="slide">{tag}<h2 class="h">Questions</h2><hr class="dbl">'
                f'<ol class="{qcls}">{lis}</ol>{foot}</section>')
    if t == "layout":
        # A model letter or envelope; geometry in inches (1 in = 72 px on the 960-px slide).
        fx, fy, fw, fh = {"page": (0.9, 2.05, 8.6, 5.05), "envelope": (0.9, 2.15, 8.4, 4.6)}[slide.get("frame", "page")]
        px = lambda v: f"{v * 72:.1f}px"
        parts = f'<div class="lframe" style="left:{px(fx)};top:{px(fy)};width:{px(fw)};height:{px(fh)}"></div>'
        for it in slide["items"]:
            x, y = fx + fw * it["x"], fy + fh * it["y"]
            if it.get("stamp"):
                parts += f'<div class="lstamp" style="left:{px(x)};top:{px(y)}">STAMP</div>'
            else:
                body = "<br>".join(fmt(l) for l in it["text"].split("\n"))
                parts += (f'<div class="litem" style="left:{px(x)};top:{px(y)};'
                          f'width:{px(fx + fw - x - 0.15)}">{body}</div>')
            if it.get("label"):
                parts += f'<div class="llabel" style="left:{px(fx + fw + 0.3)};top:{px(y)}">{esc(it["label"])}</div>'
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'{parts}{foot}</section>')
    if t == "table" and slide.get("columns"):
        # A grid table: a header row; a labeled row opens a group (heavier rule above it).
        head = "".join(f"<th>{esc(h)}</th>" for h in slide["columns"])
        body = ""
        for i, r in enumerate(slide["rows"]):
            cls = ' class="grp"' if r.get("label") and i else ""
            cells = "".join(f"<td>{fmt(c)}</td>" for c in r["cells"])
            body += f'<tr{cls}><td class="glabel">{esc(r.get("label", ""))}</td>{cells}</tr>'
        ws = slide.get("widths") or [1] * len(slide["columns"])
        cg = "".join(f'<col style="width:{100 * w / sum(ws):.2f}%">' for w in ws)
        sub = "" if slide.get("subColumn", True) else " nosub"
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'<table class="gtable{sub}"><colgroup>{cg}</colgroup><tr>{head}</tr>{body}</table>{foot}</section>')
    if t == "table":
        rows = ""
        for r in slide["rows"]:
            exs = f'<div class="tex">{fmt(r["examples"])}</div>' if r.get("examples") else ""
            rows += (f'<tr><td class="tlabel">{esc(r["label"])}</td>'
                     f'<td class="tdesc">{fmt(r["text"])}{exs}</td></tr>')
        return (f'<section class="slide"><h2 class="h">{esc(slide["heading"])}</h2><hr class="dbl">'
                f'<table class="ctable{" dense" if len(slide["rows"]) > 3 else ""}">{rows}</table>{foot}</section>')
    return ""


def build(lesson_path: Path, theme_name="light") -> Path:
    theme = get_theme(theme_name)
    _BRAND["eyebrow"] = theme.get("eyebrow", "")
    _BRAND["motto"] = theme.get("motto", "")
    data = json.loads(lesson_path.read_text())
    source = data.get("source", "")
    parts = []
    for s in expand(data["slides"]):
        parts.append(render(s, source))
        if s["type"] in ("practice", "questions") and s.get("answers"):
            parts.append(render(s, source, show_answers=True))
    slides = "\n".join(parts)
    css = font_faces(theme) + root_vars(theme) + CSS_BODY
    doc = (f'<title>{esc(data["title"])} — Slides Preview</title>'
           f'<meta name="description" content="{esc(source)}">'
           f'<style>{css}</style><div class="deck">{slides}</div>')
    out_dir = Path(__file__).resolve().parent / "build"
    out_dir.mkdir(exist_ok=True)
    suffix = "" if theme_name == "light" else f"-{theme_name}"
    out_path = out_dir / f"{numbered_stem(data['lesson'], suffix)}.html"
    out_path.write_text(doc)
    return out_path


def resolve(arg: str) -> Path:
    p = Path(arg)
    if p.suffix == ".json" and p.exists():
        return p
    cand = Path(__file__).resolve().parents[3] / "content" / "grammar" / "lessons" / f"{arg}.json"
    if cand.exists():
        return cand
    raise SystemExit(f"Lesson not found: {arg}")


if __name__ == "__main__":
    lesson, theme = "the-verb", "light"
    for a in sys.argv[1:]:
        if a in THEMES:
            theme = a
        else:
            lesson = a
    out = build(resolve(lesson), theme)
    print(f"wrote {out}  (theme: {theme})")
