#!/usr/bin/env python3
"""Lesson JSON -> .pptx deck.

Reads a lesson file from lessons/<name>.json and writes build/<name>.pptx.
The .pptx is designed to convert cleanly into native Google Slides on upload.

Usage:
    python generate_deck.py the-verb
    python generate_deck.py lessons/the-verb.json
"""
import json
import math
import re
import sys
from pathlib import Path

from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.enum.dml import MSO_LINE_DASH_STYLE

from themes import THEMES, get_theme
from lesson_order import numbered_stem
from shared import expand

# ---- Theme (colors + brand set by apply_theme before a build) --------------
INK = ACCENT = MUTED = PAPER = RULE = ANSWER = DIAGRAM = None
EYEBROW = MOTTO = ""
HEAD_FONT = BODY_FONT = "Georgia"


def apply_theme(theme):
    global INK, ACCENT, MUTED, PAPER, RULE, ANSWER, DIAGRAM
    global EYEBROW, MOTTO, HEAD_FONT, BODY_FONT
    INK = RGBColor.from_string(theme["ink"])
    ACCENT = RGBColor.from_string(theme["accent"])
    MUTED = RGBColor.from_string(theme["muted"])
    PAPER = RGBColor.from_string(theme["paper"])
    RULE = RGBColor.from_string(theme["rule"])
    ANSWER = RGBColor.from_string(theme["answer"])
    DIAGRAM = RGBColor.from_string(theme["diagram"])
    EYEBROW = theme.get("eyebrow", "")
    MOTTO = theme.get("motto", "")
    HEAD_FONT = theme.get("head_font", "Georgia")
    BODY_FONT = theme.get("body_font", "Georgia")

EMU = 914400
SLIDE_W = Inches(13.333)
SLIDE_H = Inches(7.5)
MARGIN = Inches(0.9)


def _blank(prs):
    return prs.slides.add_slide(prs.slide_layouts[6])


def _bg(slide):
    slide.background.fill.solid()
    slide.background.fill.fore_color.rgb = PAPER


def _box(slide, left, top, width, height):
    tb = slide.shapes.add_textbox(left, top, width, height)
    tf = tb.text_frame
    tf.word_wrap = True
    return tb, tf


def _run(p, text, *, size, color=None, bold=False, italic=False, font=None):
    r = p.add_run()
    r.text = text
    f = r.font
    f.size = Pt(size)
    f.bold = bold
    f.italic = italic
    f.name = font if font is not None else BODY_FONT
    f.color.rgb = color if color is not None else INK
    return r


_EMPH = re.compile(r"\*\*([^*]+)\*\*|\*([^*]+)\*")


def _richrun(p, text, *, size, color=None, bold=False, italic=False, font=None):
    """Add runs for `text`, rendering *word* spans in italic and **word** spans
    in bold accent. House rules: a word referred to as a word (use-mention) is
    wrapped in *asterisks*; **double asterisks** highlight the word an example
    sentence is showing (e.g. the relative pronoun)."""
    text = str(text)
    pos = 0
    for m in _EMPH.finditer(text):
        if m.start() > pos:
            _run(p, text[pos:m.start()], size=size, color=color, bold=bold,
                 italic=italic, font=font)
        if m.group(1) is not None:
            _run(p, m.group(1), size=size, color=ACCENT, bold=True, italic=italic, font=font)
        else:
            _run(p, m.group(2), size=size, color=color, bold=bold, italic=True, font=font)
        pos = m.end()
    if pos < len(text) or pos == 0:
        _run(p, text[pos:], size=size, color=color, bold=bold, italic=italic, font=font)


def _hanging_indent(p, amount):
    """Give a paragraph a hanging indent (wrapped lines indent by `amount` EMU)."""
    pPr = p._p.get_or_add_pPr()
    pPr.set("marL", str(int(amount)))
    pPr.set("indent", str(-int(amount)))


def _rule(slide, top, left=MARGIN, width=None, thickness=Pt(2), color=None):
    if width is None:
        width = SLIDE_W - 2 * MARGIN
    ln = slide.shapes.add_shape(1, left, top, width, thickness)  # rectangle
    ln.fill.solid()
    ln.fill.fore_color.rgb = color if color is not None else RULE
    ln.line.fill.background()
    ln.shadow.inherit = False
    return ln


def _double_rule(slide, top, left=MARGIN, width=None):
    """Thick-then-thin letterpress rule, echoing Harvey's title pages."""
    _rule(slide, top, left=left, width=width, thickness=Pt(3), color=ACCENT)
    _rule(slide, top + Pt(5), left=left, width=width, thickness=Pt(1), color=RULE)


def _line(slide, x1, y1, x2, y2, color=None, width=Pt(1.5), dashed=False):
    # A freeform, not a connector: Google Slides fails to import python-pptx
    # connector shapes (<p:cxnSp>), while Keynote/PowerPoint accept them.
    ff = slide.shapes.build_freeform(x1, y1, scale=1.0)
    ff.add_line_segments([(x2, y2)], close=False)
    cn = ff.convert_to_shape()
    cn.fill.background()
    cn.line.color.rgb = color if color is not None else DIAGRAM
    cn.line.width = width
    if dashed:
        cn.line.dash_style = MSO_LINE_DASH_STYLE.DASH
    cn.shadow.inherit = False
    return cn


# ---- Reed-Kellogg sentence diagram -----------------------------------------
DIAG_CHW = int(Inches(0.115))   # approx width per character at 18pt Georgia
DIAG_PAD = int(Inches(0.17))    # padding on each side of a word (gap for dividers)


def _slot_w(text):
    return len(text) * DIAG_CHW + 2 * DIAG_PAD


def _diag_word(slide, left, base_y, width, text):
    h = Inches(0.32)
    tb = slide.shapes.add_textbox(left, base_y - h, width, h)
    tf = tb.text_frame
    tf.word_wrap = False
    tf.margin_left = 0
    tf.margin_right = 0
    tf.margin_top = 0
    tf.margin_bottom = Pt(2)
    tf.vertical_anchor = MSO_ANCHOR.BOTTOM
    p = tf.paragraphs[0]
    p.alignment = PP_ALIGN.CENTER
    _run(p, text, size=18, color=DIAGRAM)


def _mlist(m):
    """Normalize a modifier field (None | str | list) to a list of words."""
    if not m:
        return []
    return [m] if isinstance(m, str) else list(m)


def _appo(a):
    """Normalize an appositive field (None | str | {"word", "mod"}) to a dict."""
    if not a:
        return None
    if isinstance(a, str):
        return {"word": a, "mod": []}
    return {"word": a["word"], "mod": _mlist(a.get("mod"))}


def _appos(a):
    """Normalize an object-appositive field (None | str | dict | list) to a list of dicts."""
    if not a:
        return []
    return [_appo(x) for x in (a if isinstance(a, list) else [a])]


def _oappo_w(a):
    return sum(_slot_w(f"({x['word']})") for x in _appos(a))


def _draw_mods(slide, cx, base_y, words):
    """Hang one or more adjective-element modifiers — articles, adjectives,
    possessives, demonstratives — on down-right slants beneath a word centered
    at cx. Several modifiers step to the right, the way Harvey stacks them
    (e.g. 'an' and 'easy' both under 'task')."""
    dx, dy, gap, spread = Inches(0.24), Inches(0.34), Inches(0.06), Inches(0.09)
    n = len(words)
    wx = cx + dx
    prev = 0
    for i, word in enumerate(words):
        w = _slot_w(word)
        if i:
            wx += prev / 2 + w / 2 + gap
        anchor = cx + int((i - (n - 1) / 2) * spread)   # slant tops fan under the noun
        _line(slide, anchor, base_y, wx, base_y + dy)
        _diag_word(slide, wx - w / 2, base_y + dy + Inches(0.30), w, word)
        prev = w



# A modifier may also be a phrase — {"prep", "obj", "mod", "o", "omod"} — hung
# modern Reed-Kellogg style: the preposition on a slant, its object on a short
# line beneath (with its own modifiers, and an object after a divider for an
# infinitive like "to write | letter"). An infinitive keeps "to" with its verb
# in `obj` (Harvey: the two parts are not separated) and omits `prep`.
PH_DX, PH_DY = int(Inches(0.36)), int(Inches(0.55))   # phrase slant run / drop
MOD_DX, MOD_GAP, MOD_LEAD = int(Inches(0.24)), int(Inches(0.14)), int(Inches(0.10))


def _ph_dx(m):
    """A phrase slant's run:  long enough that its preposition label (16pt) fits along it."""
    need = len(m.get("prep") or "") * DIAG_CHW * 0.9 + Inches(0.3)
    return int(max(PH_DX, math.sqrt(max(0, need * need - PH_DY * PH_DY))))


def _is_phrase(m):
    # Any dict but a word-with-modifier (compound modifiers are tested for first).
    return isinstance(m, dict) and "word" not in m


# A word modifier that has its own modifier ({"word": "much", "mod": "so"}): the
# word on its slant, underlined, with the adverb hung beneath it on a slant.
WM_DY = int(Inches(0.70))


def _is_wmod(m):
    return isinstance(m, dict) and "word" in m


def _wmod_geom(a, m):
    """(center of the word, right edge) for a word-with-modifier anchored at a."""
    w = _slot_w(m["word"])
    c = a + max(MOD_DX, w / 2)
    return c, max(c + w / 2, _mods_right(c, _mlist(m.get("mod"))))


# A clause hung on a phrase's object ({"prep", "obj", "clause": {...}}): the
# clause on its own baseline below, a dashed line from its relative up to the object.
PCL_DROP = int(Inches(0.70))


def _clause_w(cl):
    slots = _slot_layout(cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                         smod=cl.get("smod"), pmod=cl.get("pmod"), omod=cl.get("omod"))
    return max(l + w for l, w in slots.values())


def _plan_pmods(o, pmod, omod=None):
    """A predicate with an object lays out two or more word modifiers left to
    right, so they don't step under the object's own."""
    ms = _mlist(pmod)
    return bool(o) and bool(ms) and all(isinstance(m, str) for m in ms) and (
        len(ms) > 1 or any(isinstance(m, dict) for m in _mlist(omod)))


def _mods_depth(mods):
    """How far a slot's modifiers reach below its baseline (EMU)."""
    d = 0
    for m in _mlist(mods):
        if _is_wmod(m):
            d = max(d, WM_DY + Inches(0.64))
        elif _is_phrase(m):
            pd = PH_DY + (Inches(0.64) if (m.get("mod") or m.get("omod")) else Inches(0.1))
            if m.get("clause"):
                pd = PH_DY + PCL_DROP + _clause_depth(m["clause"])
            d = max(d, pd)
        else:
            d = max(d, Inches(0.64))
    return int(d)


def _clause_depth(cl):
    """Height of a clause diagram from its top: baseline plus modifiers."""
    return int(Inches(0.30) + max(Inches(0.15), *(_mods_depth(cl.get(k)) for k in ("smod", "pmod", "omod"))))


def _mods_right(cx, words):
    """Rightmost x reached by _draw_mods(cx, words), without drawing."""
    gap, wx, prev, right = Inches(0.06), cx + MOD_DX, 0, cx
    for i, word in enumerate(words):
        w = _slot_w(word)
        if i:
            wx += prev / 2 + w / 2 + gap
        right = max(right, wx + w / 2)
        prev = w
    return right


def _mod_plan(items):
    """Lay out a slot's modifiers left to right when any is a phrase, each
    starting clear of the one before so no slant crosses another's line.
    Returns ([(item, anchor offset)], span) with offsets from the slot's left."""
    plan, a = [], MOD_LEAD
    for m in items:
        plan.append((m, a))
        if _is_comp(m):
            end = _cmod_geom(a, m)[1]
        elif _is_wmod(m):
            end = _wmod_geom(a, m)[1]
        elif _is_phrase(m):
            hx = a + _ph_dx(m)
            wobj = _slot_w(m["obj"])
            end = hx + wobj + (_slot_w(m["o"]) if m.get("o") else 0)
            end = max(end, _mods_right(hx + wobj / 2, _mlist(m.get("mod"))))
            if m.get("o"):
                end = max(end, _mods_right(hx + wobj + _slot_w(m["o"]) / 2, _mlist(m.get("omod"))))
            if m.get("clause"):
                cl = m["clause"]
                end = max(end, hx + CLAUSE_INSET - _clause_rel(cl) + _clause_w(cl))
        else:
            w = _slot_w(m)
            end = a + max(MOD_DX, w / 2) + w / 2
        a = int(end + MOD_GAP)
    return plan, a


STEM_CX = int(Inches(0.14))     # where a compound slot's word modifiers hang on its stem


def _stem_w(ms):
    """Length of the shared stem before a fork, long enough to hang the
    compound's word modifiers (e.g. *Your* in "Your levity and heedlessness")."""
    return int(_mods_right(STEM_CX, ms) + MOD_GAP)


def _wslot(word, mods, plan=False):
    """A slot's baseline width: the word's, or wider to seat its phrases — or,
    for a compound with word modifiers, a stem to hang them on before the fork."""
    ms = _mlist(mods)
    w = _ww(word)
    if _is_comp(word) and ms and all(isinstance(m, str) for m in ms):
        return w + _stem_w(ms)
    if plan or any(isinstance(m, dict) for m in ms):
        w = max(w, _mod_plan(ms)[1])
    return w


def _draw_slot_mods(slide, left, width, base_y, mods, word=None, plan=False):
    """Hang a slot's modifiers: centered under the word as before when they are
    all single words; laid out left to right when a phrase is among them; on
    the stem before the fork when the word is compound."""
    ms = _mlist(mods)
    if not ms:
        return
    if _is_comp(word) and all(isinstance(m, str) for m in ms):
        _draw_mods(slide, left + STEM_CX, base_y, ms)
        return
    if not plan and not any(isinstance(m, dict) for m in ms):
        _draw_mods(slide, left + width / 2, base_y, ms)
        return
    for m, off in _mod_plan(ms)[0]:
        a = left + off
        if _is_comp(m):
            _draw_cmod(slide, a, base_y, m)
            continue
        if _is_wmod(m):
            w = _slot_w(m["word"])
            c, _ = _wmod_geom(a, m)
            ub = base_y + WM_DY
            _line(slide, int(a), base_y, int(c), base_y + Inches(0.34))
            _diag_word(slide, int(c - w / 2), base_y + Inches(0.64), w, m["word"])
            _line(slide, int(c - w / 2 + Inches(0.08)), ub, int(c + w / 2 - Inches(0.08)), ub)
            _draw_mods(slide, c, ub, _mlist(m.get("mod")))
            continue
        if not _is_phrase(m):
            w = _slot_w(m)
            c = a + max(MOD_DX, w / 2)
            _line(slide, int(a), base_y, int(c), base_y + Inches(0.34))
            _diag_word(slide, int(c - w / 2), base_y + Inches(0.64), w, m)
            continue
        hx, hy = a + _ph_dx(m), base_y + PH_DY
        wobj = _slot_w(m["obj"])
        wo = _slot_w(m["o"]) if m.get("o") else 0
        _line(slide, int(a), base_y, int(hx), hy)                 # slant
        _line(slide, int(hx), hy, int(hx + wobj + wo), hy)        # object line
        _diag_word(slide, int(hx), hy, wobj, m["obj"])
        if m.get("o"):
            _line(slide, int(hx + wobj), hy - Inches(0.26), int(hx + wobj), hy)
            _diag_word(slide, int(hx + wobj), hy, wo, m["o"])
            if m.get("omod"):
                _draw_mods(slide, hx + wobj + wo / 2, hy, _mlist(m["omod"]))
        if m.get("mod"):
            _draw_mods(slide, hx + wobj / 2, hy, _mlist(m["mod"]))
        if m.get("clause"):
            cl = m["clause"]
            anchor, ctop = hx + CLAUSE_INSET, hy + PCL_DROP
            _draw_diagram(slide, int(anchor - _clause_rel(cl)), int(ctop), cl["s"], cl.get("p", ""),
                          cl.get("o"), cl.get("c"), smod=cl.get("smod"), pmod=cl.get("pmod"),
                          omod=cl.get("omod"))
            _line(slide, int(anchor), int(hy), int(anchor), int(ctop + Inches(0.02)), dashed=True)
        if m.get("prep"):
            # The preposition written along its slant, just above-right of the line.
            ang = math.atan2(PH_DY, hx - a)
            off = Inches(0.13)
            mx = (a + hx) / 2 + math.sin(ang) * off
            my = (base_y + hy) / 2 - math.cos(ang) * off
            pw, ph = _slot_w(m["prep"]), Inches(0.3)
            tb = slide.shapes.add_textbox(int(mx - pw / 2), int(my - ph / 2), int(pw), int(ph))
            tb.rotation = math.degrees(ang)
            tf = tb.text_frame
            tf.word_wrap = False
            tf.margin_left = tf.margin_right = tf.margin_top = tf.margin_bottom = 0
            tf.vertical_anchor = MSO_ANCHOR.MIDDLE
            pp = tf.paragraphs[0]
            pp.alignment = PP_ALIGN.CENTER
            _run(pp, m["prep"], size=16, color=DIAGRAM)


def _has_phrase(*mods):
    return any(_is_phrase(m) for ms in mods for m in _mlist(ms))


# A compound element — {"parts": [...], "conj": "and"} — as a subject, predicate,
# or object is drawn as a modern Reed-Kellogg fork: the baseline splits into one
# branch per part and closes again, a dashed line joins the branches, and the
# conjunction is written beside it (Harvey: "between the last two parts only").
# As a modifier it hangs as one slant per part, the slant ends joined by a dashed
# line with the conjunction between the last two words.
FORK_G, FORK_DX, FORK_STUB = int(Inches(0.78)), int(Inches(0.3)), int(Inches(0.16))


def _is_comp(x):
    return isinstance(x, dict) and "parts" in x


def _ww(word):
    """Baseline width of a slot's word, of the fork for a compound one, or of
    the pedestal clause for a noun clause."""
    if _is_ncl(word):
        return _ncl_w(word)
    if _is_comp(word):
        # The fork is wide enough for its parts and for the conjunction written inside it.
        inner = max(max(_slot_w(p) for p in word["parts"]),
                    _slot_w(word.get("conj", "and")) + int(Inches(0.12)))
        return 2 * (FORK_STUB + FORK_DX) + inner
    return _slot_w(word)


def _reach(word):
    """How far a compound slot's fork spreads above (and below) the baseline."""
    return int((len(word["parts"]) - 1) / 2 * FORK_G) if _is_comp(word) else 0


def _draw_slot_word(slide, left, width, base, word):
    if _is_ncl(word):
        _draw_ncl(slide, left, width, base, word)
        return
    if not _is_comp(word):
        # A slot stretched to seat its phrases keeps the word at the line's start.
        _diag_word(slide, left, base, min(width, _slot_w(word)), word)
        return
    stem = max(0, width - _ww(word))     # the fork starts after any stem
    left, width = left + stem, width - stem
    parts = word["parts"]
    n = len(parts)
    ys = [base + int((i - (n - 1) / 2) * FORK_G) for i in range(n)]
    l1, r2 = left + FORK_STUB, left + width - FORK_STUB
    l2, r1 = l1 + FORK_DX, r2 - FORK_DX
    for part, y in zip(parts, ys):
        _line(slide, int(l1), base, int(l2), y)
        _line(slide, int(l2), y, int(r1), y)
        _line(slide, int(r1), y, int(r2), base)
        _diag_word(slide, int(l2), y, int(r1 - l2), part)
    xd = int(l2 + Inches(0.06))
    _line(slide, xd, ys[0], xd, ys[-1], dashed=True)
    cj = word.get("conj", "and")
    _diag_word(slide, int(xd + Inches(0.02)), ys[-2] + Inches(0.40), _slot_w(cj), cj)


def _baseline(slide, base, left, xend, slots):
    """The baseline from left to xend, open across the inside of each fork."""
    x = left
    for sl, sw, word in sorted(slots, key=lambda t: t[0]):
        if _is_comp(word):
            stem = max(0, sw - _ww(word))
            _line(slide, int(x), base, int(sl + stem + FORK_STUB), base)
            x = sl + sw - FORK_STUB
    _line(slide, int(x), base, int(xend), base)


def _cmod_geom(a, m):
    """Slants of a compound modifier starting at anchor a: [(anchor, end x,
    word width)], and the right edge reached."""
    parts = m["parts"]
    wcj = _slot_w(m.get("conj", "and"))
    out, edge = [], None
    for i, p in enumerate(parts):
        w = _slot_w(p)
        if edge is None:
            c = a + max(MOD_DX, w / 2)
        else:
            c = edge + w / 2
        out.append((c - max(MOD_DX, w / 2), c, w))
        gap = wcj - DIAG_PAD if i == len(parts) - 2 else int(Inches(0.06))
        edge = c + w / 2 + gap
    return out, out[-1][1] + out[-1][2] / 2


def _draw_cmod(slide, a, base_y, m):
    geom, _ = _cmod_geom(a, m)
    dy = Inches(0.34)
    for part, (x, c, w) in zip(m["parts"], geom):
        _line(slide, int(x), base_y, int(c), base_y + dy)
        _diag_word(slide, int(c - w / 2), base_y + Inches(0.64), w, part)
    for (_, c1, _), (_, c2, _) in zip(geom, geom[1:]):
        _line(slide, int(c1), base_y + dy, int(c2), base_y + dy, dashed=True)
    (_, c1, w1), (_, c2, w2) = geom[-2], geom[-1]
    cj = m.get("conj", "and")
    wcj = _slot_w(cj)
    mid = ((c1 + w1 / 2) + (c2 - w2 / 2)) / 2
    _diag_word(slide, int(mid - wcj / 2), base_y + Inches(0.64), wcj, cj)

# A noun clause used as a subject or object — {"clause": {s, p, o, c, smod, ...},
# "link": "that"} — stands on a pedestal (modern Reed-Kellogg): its own baseline
# raised above the slot, a stilt dropping to the main line. Harvey's introducing
# connective is written in parentheses before the clause, as in his
# "(That) he | is : sick".
PED_H = int(Inches(1.05))       # main baseline -> pedestal clause's baseline


def _is_ncl(x):
    return isinstance(x, dict) and "clause" in x


def _ncl_link(x):
    return f"({x['link']})" if x.get("link") else ""


def _ncl_core_w(cl):
    slots = _slot_layout(cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                         smod=cl.get("smod"), pmod=cl.get("pmod"), omod=cl.get("omod"))
    return max(l + w for l, w in slots.values())


def _ncl_w(x):
    lk = _ncl_link(x)
    return (_slot_w(lk) if lk else 0) + _ncl_core_w(x["clause"]) + int(Inches(0.1))


def _up(word):
    """How far a slot reaches above the baseline: a fork's upper branches, or a
    noun clause standing on its pedestal."""
    if _is_ncl(word):
        return PED_H + int(Inches(0.10))
    return _reach(word)


def _draw_ncl(slide, left, width, base, x):
    cl = x["clause"]
    lk = _ncl_link(x)
    lw = _slot_w(lk) if lk else 0
    cbase = base - PED_H
    cleft = left + lw
    _draw_diagram(slide, int(cleft), int(cbase - Inches(0.30)), cl["s"], cl.get("p", ""),
                  cl.get("o"), cl.get("c"), smod=cl.get("smod"), pmod=cl.get("pmod"),
                  omod=cl.get("omod"))
    if lk:
        _diag_word(slide, int(left), int(cbase), int(lw), lk)
    # The stilt: from the middle of the clause's baseline down to the main line —
    # or, when phrases hang under its predicate or object, from under a bare subject.
    if _has_phrase(cl.get("pmod"), cl.get("omod")) and not cl.get("smod"):
        sx = int(cleft + _wslot(cl["s"], []) / 2)
    else:
        sx = int(cleft + _ncl_core_w(cl) / 2)
    _line(slide, sx, int(cbase), sx, int(base))


CLAUSE_DROP = Inches(0.92)      # main baseline -> top of a hanging clause's diagram
CLAUSE_INSET = Inches(0.12)     # where a dashed connector meets its antecedent word
PHRASE_CLEAR = Inches(0.55)     # extra drop so a clause clears the main line's phrases


def _overhang(ws, smod, pmod):
    """Extra room after the subject when its word modifiers step right past it
    and the predicate's modifiers are laid out from the predicate's left edge."""
    sm, pm = _mlist(smod), _mlist(pmod)
    if not sm or any(isinstance(m, dict) for m in sm):
        return 0
    # Three or more stepped modifiers run well under the predicate:  seat them all.
    if len(sm) < 3 and not any(isinstance(m, dict) for m in pm):
        return 0
    return max(0, int(_mods_right(ws / 2, sm) + MOD_GAP - ws))


def _slot_layout(s, p, o=None, c=None, sappo=None, smod=None, pmod=None, omod=None):
    """(left edge, width) of the subject, predicate, and object slots, relative to
    the diagram's left — the same geometry _draw_diagram lays out."""
    ap = _appo(sappo)
    ws = _wslot(s, smod)
    sreg = ws + (_slot_w(f"({ap['word']})") if ap else _overhang(ws, smod, pmod))
    if c:
        wc, wp = _slot_w(c), _wslot(p, pmod)
        return {"s": (0, ws), "c": (sreg, wc), "p": (sreg + wc, wp)}
    wp = _wslot(p, pmod, _plan_pmods(o, pmod, omod))
    out = {"s": (0, ws), "p": (sreg, wp)}
    if o:
        out["o"] = (sreg + wp, _wslot(o, omod))
    return out


# A conjunctive adverb (*where*, *when*) does two jobs (Harvey §101.8): it modifies the verb of its own
# clause and joins that clause to the word the clause modifies. A clause names it as `via` (it is also
# one of the clause's `pmod`, on its usual slant): the dashed connector then drops from the modified
# word to the clause's baseline just past the verb's last letter, and hooks onto the END of the
# adverb's slant — meeting the adverb, not the verb, and passing through no word. Mirrors preview.py.
VIA_GAP = Inches(0.06)


def _via_geom(cl):
    """(x where the connector drops, end x of the adverb's slant), relative to the clause's left."""
    slots = _slot_layout(cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                         smod=cl.get("smod"), pmod=cl.get("pmod"), omod=cl.get("omod"))
    pl, pw = slots["p"]
    ms = _mlist(cl.get("pmod"))
    end = pl + pw / 2
    if _plan_pmods(cl.get("o"), cl.get("pmod"), cl.get("omod")) or any(isinstance(m, dict) for m in ms):
        for m, off in _mod_plan(ms)[0]:
            if m == cl["via"]:
                end = pl + off + max(MOD_DX, _slot_w(m) / 2)
    else:                                   # _draw_mods: stepped right from under the word
        wx, prev = pl + pw / 2 + Inches(0.24), 0
        for i, m in enumerate(ms):
            w = _slot_w(m)
            if i:
                wx += prev / 2 + w / 2 + Inches(0.06)
            if m == cl["via"]:
                end = wx
            prev = w
    cross = max(pl + pw / 2 + len(cl.get("p", "")) * DIAG_CHW / 2 + VIA_GAP, end)
    return cross, end


def _clause_rel(cl):
    """Center of a clause's relative pronoun (the slot named by cl["rel"]),
    relative to the clause diagram's left edge — or, for a conjunctive adverb
    (`via`), where its connector drops."""
    if cl.get("via"):
        return _via_geom(cl)[0]
    slots = _slot_layout(cl["s"], cl.get("p", ""), cl.get("o"), cl.get("c"),
                         smod=cl.get("smod"), pmod=cl.get("pmod"), omod=cl.get("omod"))
    rl, rw = slots[cl.get("rel", "s")]
    return rl + rw / 2


def _clause_shift(s, p, o, c, sappo, clauses, mods=(None, None, None)):
    """How far to push the main line right so each hanging clause can sit with
    its relative straight beneath the antecedent's left end."""
    slots = _slot_layout(s, p, o, c, sappo, *mods)
    need = [_clause_rel(cl) - (slots[k][0] + CLAUSE_INSET)
            for k, cl in clauses.items() if cl and k in slots]
    return int(max([0] + need))


def _draw_clause(slide, left, base, ante, cl, drop=CLAUSE_DROP, ante_mods=False):
    """Hang a relative clause beneath its antecedent (modern Reed-Kellogg): the
    clause on its own baseline — its own subject | predicate — with a dashed line
    dropping straight from the antecedent's left end to the relative pronoun.
    An adverbial clause names the modified slot as its "rel" (usually "p") and
    may set `link`, the connective written beside the dashed line (a true
    conjunction: *if*, *though*), or `via`, a conjunctive adverb among its own
    `pmod` (*where*, *when*) that the dashed line hooks onto (see _via_geom).
    `ante` is the antecedent's (left, width) relative to `left`. Returns the
    clause's right edge (EMU)."""
    anchor = left + ante[0] + CLAUSE_INSET
    cl_left = int(anchor - _clause_rel(cl))
    ctop = base + drop
    right = _draw_diagram(slide, cl_left, ctop, cl["s"], cl.get("p", ""), cl.get("o"),
                          cl.get("c"), smod=cl.get("smod"), pmod=cl.get("pmod"),
                          omod=cl.get("omod"))
    if cl.get("via"):
        cbase = ctop + Inches(0.30) + max(_up(w) for w in (cl["s"], cl.get("p", ""), cl.get("o")))
        end = cl_left + _via_geom(cl)[1]
        _line(slide, int(anchor), base, int(anchor), int(cbase), dashed=True)
        _line(slide, int(anchor), int(cbase), int(end), int(cbase + Inches(0.34)), dashed=True)
    else:
        _line(slide, int(anchor), base, int(anchor), ctop + Inches(0.02), dashed=True)
    if cl.get("link"):
        # A connective (e.g. the *when* of an adverbial clause) written on the connector.
        # On the connector's left when the antecedent's own modifiers hang to the right.
        lw = _slot_w(cl["link"])
        if ante_mods:
            _diag_word(slide, int(anchor - Inches(0.06) - lw), base + Inches(0.58), lw, cl["link"])
        else:
            lx = int(anchor + Inches(0.06))
            _diag_word(slide, lx, base + Inches(0.58), lw, cl["link"])
            right = max(right, lx + lw)
    return right


def _draw_diagram(slide, left, top, s, p, o=None, c=None,
                  smod=None, pmod=None, omod=None, sappo=None,
                  sclause=None, pclause=None, oclause=None, oappo=None):
    """Baseline subject | predicate | object, or Harvey's copular form
    subject | copula : predicate when `c` is given. `smod`/`pmod`/`omod` hang
    adjective-element modifiers on slants beneath the subject, predicate-noun,
    or object (each a word or a list). `sappo` sets an appositive, drawn in
    parentheses on the baseline beside the subject (modern Reed-Kellogg), with
    its own modifier on a slant; `oappo` does the same after the object (a list
    sets several, as "all (mind) (will)"). `sclause`/`pclause`/`oclause` hang a relative
    clause beneath that slot (see _draw_clause); the main line shifts right to
    make room for it. Returns the right edge (EMU)."""
    left += _clause_shift(s, p, o, c, sappo, {"s": sclause, "p": pclause, "o": oclause},
                          (smod, pmod, omod))
    up = max(_up(w) for w in (s, p, o))
    base = top + Inches(0.30) + up
    top_line = base - Inches(0.26)
    below = Inches(0.13)
    sm, pm, om = _mlist(smod), _mlist(pmod), _mlist(omod)
    ap = _appo(sappo)
    ws = _wslot(s, sm)
    appo_text = f"({ap['word']})" if ap else ""
    wappo = _slot_w(appo_text) if ap else 0
    sreg = ws + (wappo if ap else _overhang(ws, sm, pm))   # subject word + any appositive

    def draw_subject():
        _draw_slot_word(slide, left, ws, base, s)
        _draw_slot_mods(slide, left, ws, base, sm, s)
        if ap:
            _diag_word(slide, left + ws, base, wappo, appo_text)
            if ap["mod"]:
                _draw_mods(slide, left + ws + wappo / 2, base, ap["mod"])

    if c:
        # Harvey: "Iron | is : heavy" — copula set off from the predicate, not folded in.
        wc, wp = _slot_w(c), _wslot(p, pm)
        x1 = left + sreg
        x2 = x1 + wc
        xend = x2 + wp
        _baseline(slide, base, left, xend, [(left, ws, s), (x2, wp, p)])
        _line(slide, x1, top_line, x1, base + below)     # subject | (crosses, principal split)
        _line(slide, x2, top_line, x2, base)             # copula : predicate (stops at baseline)
        draw_subject()
        _diag_word(slide, x1, base, wc, c)
        _draw_slot_word(slide, x2, wp, base, p)
        _draw_slot_mods(slide, x2, wp, base, pm, p)
        return _hang_clauses(slide, left, base, xend, s, p, o, c, sappo,
                             sclause, pclause, oclause, (sm, pm, om))
    pplan = _plan_pmods(o, pm, om)
    wp = _wslot(p, pm, pplan)
    wo = _wslot(o, om) if o else 0
    x1 = left + sreg
    x2 = x1 + wp
    xend = x2 + wo + (_oappo_w(oappo) if o else 0)
    _baseline(slide, base, left, xend, [(left, ws, s), (x1, wp, p)] + ([(x2, wo, o)] if o else []))
    _line(slide, x1, top_line, x1, base + below)        # subject | predicate (crosses)
    if o:
        _line(slide, x2, top_line, x2, base)            # predicate | object (stops)
    draw_subject()
    _draw_slot_word(slide, x1, wp, base, p)
    if o:
        _draw_slot_word(slide, x2, wo, base, o)
    _draw_slot_mods(slide, x1, wp, base, pm, p, pplan)
    if o:
        _draw_slot_mods(slide, x2, wo, base, om, o)
        # Appositives of the object, each in parentheses after it, with its own modifier.
        xa = x2 + wo
        for a in _appos(oappo):
            wa = _slot_w(f"({a['word']})")
            _diag_word(slide, xa, base, wa, f"({a['word']})")
            if a["mod"]:
                _draw_mods(slide, xa + wa / 2, base, a["mod"])
            xa += wa
    return _hang_clauses(slide, left, base, xend, s, p, o, c, sappo,
                         sclause, pclause, oclause, (sm, pm, om))


def _hang_clauses(slide, left, base, xend, s, p, o, c, sappo, sclause, pclause, oclause,
                  mods=(None, None, None)):
    slots = _slot_layout(s, p, o, c, sappo, *mods)
    drop = CLAUSE_DROP + (PHRASE_CLEAR if _has_phrase(*mods) else 0)
    for (key, cl), ms in zip((("s", sclause), ("p", pclause), ("o", oclause)), mods):
        if cl and key in slots:
            xend = max(xend, _draw_clause(slide, left, base, slots[key], cl, drop, bool(_mlist(ms))))
    return xend


def _footer(slide, source, title=False):
    # The source line sits on the title slide only; on every slide after, it is clutter.
    if not title:
        return
    _, tf = _box(slide, MARGIN, SLIDE_H - Inches(0.6),
                 SLIDE_W - 2 * MARGIN, Inches(0.4))
    p = tf.paragraphs[0]
    _run(p, source, size=10, color=MUTED, italic=True)


def _heading(slide, text):
    _, tf = _box(slide, MARGIN, Inches(0.7),
                 SLIDE_W - 2 * MARGIN, Inches(1.0))
    p = tf.paragraphs[0]
    _run(p, text, size=34, color=ACCENT, bold=True, font=HEAD_FONT)
    _double_rule(slide, Inches(1.65))


# ---- Slide renderers -------------------------------------------------------
def render_title(slide, s, source):
    _bg(slide)
    # Eyebrow, small-caps, echoing the book's title page
    _, tfe = _box(slide, MARGIN, Inches(1.7), SLIDE_W - 2 * MARGIN, Inches(0.5))
    pe = tfe.paragraphs[0]
    pe.alignment = PP_ALIGN.CENTER
    _run(pe, EYEBROW, size=15, color=MUTED, bold=True, font=HEAD_FONT)

    _double_rule(slide, Inches(2.45), left=Inches(4.4), width=Inches(4.5))

    _, tf = _box(slide, MARGIN, Inches(2.7), SLIDE_W - 2 * MARGIN, Inches(2.2))
    tf.vertical_anchor = MSO_ANCHOR.MIDDLE
    p = tf.paragraphs[0]
    p.alignment = PP_ALIGN.CENTER
    _run(p, s["title"], size=60, color=ACCENT, bold=True, font=HEAD_FONT)
    if s.get("subtitle"):
        p2 = tf.add_paragraph()
        p2.alignment = PP_ALIGN.CENTER
        p2.space_before = Pt(18)
        _run(p2, s["subtitle"], size=22, color=MUTED, italic=True)

    _double_rule(slide, Inches(5.05), left=Inches(4.4), width=Inches(4.5))

    if MOTTO:
        _, tfm = _box(slide, MARGIN, Inches(5.4), SLIDE_W - 2 * MARGIN, Inches(0.5))
        pm = tfm.paragraphs[0]
        pm.alignment = PP_ALIGN.CENTER
        _run(pm, MOTTO, size=15, color=ACCENT, italic=True)

    _footer(slide, source, title=True)


def render_definition(slide, s, source):
    _bg(slide)
    _heading(slide, s["term"])
    _, tf = _box(slide, MARGIN, Inches(2.1),
                 SLIDE_W - 2 * MARGIN, Inches(1.6))
    p = tf.paragraphs[0]
    _richrun(p, s["text"], size=30, color=INK, italic=True, font=BODY_FONT)

    if s.get("examples"):
        _, tf2 = _box(slide, MARGIN, Inches(3.9),
                      SLIDE_W - 2 * MARGIN, Inches(2.6))
        head = tf2.paragraphs[0]
        _run(head, "EXAMPLES", size=15, color=ACCENT, bold=True)
        for ex in s["examples"]:
            p = tf2.add_paragraph()
            p.space_before = Pt(6)
            _run(p, "•  ", size=22, color=ACCENT, bold=True)
            _richrun(p, ex, size=22, color=INK)
    _footer(slide, source)


def render_concept(slide, s, source):
    _bg(slide)
    _heading(slide, s["heading"])
    _, tf = _box(slide, MARGIN, Inches(2.0),
                 SLIDE_W - 2 * MARGIN, Inches(4.6))
    first = True
    for b in s["bullets"]:
        p = tf.paragraphs[0] if first else tf.add_paragraph()
        first = False
        p.space_after = Pt(12)
        _run(p, "•  ", size=24, color=ACCENT, bold=True)
        _richrun(p, b, size=24, color=INK)
    _footer(slide, source)


def render_practice(slide, s, source, show_answers=False):
    _bg(slide)
    _heading(slide, s["heading"])
    if show_answers:
        _, tft = _box(slide, SLIDE_W - MARGIN - Inches(2.6), Inches(0.3),
                      Inches(2.6), Inches(0.4))
        pt = tft.paragraphs[0]
        pt.alignment = PP_ALIGN.RIGHT
        _run(pt, "ANSWER KEY", size=14, color=ACCENT, bold=True)

    _, tf = _box(slide, MARGIN, Inches(1.95),
                 SLIDE_W - 2 * MARGIN, Inches(1.1))
    p = tf.paragraphs[0]
    _richrun(p, s["instruction"], size=18, color=MUTED, italic=True)

    answers = s.get("answers") or []
    is_diagram = bool(answers) and isinstance(answers[0], dict)

    if show_answers and is_diagram:
        _practice_diagram_answers(slide, s, answers)
    else:
        _practice_item_columns(slide, s, answers if show_answers else None)
    _footer(slide, source)


def _practice_item_columns(slide, s, answers):
    """Two columns of numbered items. Answers sit on their own line beneath
    each item, unless the slide sets "answerInline" (then they follow inline —
    good for long sentences with a one-word answer)."""
    items = s["items"]
    inline = s.get("answerInline", False)
    dense = len(items) > 12          # a long list of single words: tighter rows, taller box
    mid = (len(items) + 1) // 2
    cols = [items[:mid], items[mid:]]
    gap = Inches(0.3)                         # tighter gap between columns
    usable = SLIDE_W - MARGIN - Inches(0.6)   # narrower right cushion -> wider columns
    col_w = (usable - gap) / 2
    for ci, col in enumerate(cols):
        left = MARGIN + ci * (col_w + gap)
        _, tf = _box(slide, left, Inches(3.1), col_w, Inches(3.9 if dense else 3.5))
        first = True
        for i, it in enumerate(col):
            n = ci * mid + i + 1
            p = tf.paragraphs[0] if first else tf.add_paragraph()
            first = False
            p.space_after = Pt(4 if dense else 10 if (not answers or inline) else 4)
            _run(p, f"{n}.  ", size=22, color=ACCENT, bold=True)
            _richrun(p, it, size=22, color=INK)
            if answers and n - 1 < len(answers):
                if inline:
                    _run(p, "   ", size=22, color=ANSWER)
                    _richrun(p, answers[n - 1], size=22, color=ANSWER, bold=True)
                else:
                    pa = tf.add_paragraph()
                    pa.space_after = Pt(14)
                    _run(pa, "     ", size=20, color=ANSWER)   # small hanging indent
                    _richrun(pa, answers[n - 1], size=20, color=ANSWER, bold=True)


def _practice_diagram_answers(slide, s, answers):
    """Single column of Reed-Kellogg diagrams, one per item."""
    items = s["items"]
    y = Inches(3.15)
    row_h = Inches(0.72)
    for i, a in enumerate(answers):
        _, tf = _box(slide, MARGIN, y - Inches(0.02), Inches(0.5), Inches(0.4))
        _run(tf.paragraphs[0], f"{i + 1}.", size=18, color=ACCENT, bold=True)
        _draw_diagram(slide, MARGIN + Inches(0.55), y,
                      a["s"], a["p"], a.get("o"), a.get("c"))
        y += row_h


def render_questions(slide, s, source, show_answers=False):
    _bg(slide)
    _heading(slide, "Questions")
    if show_answers:
        _, tft = _box(slide, SLIDE_W - MARGIN - Inches(2.6), Inches(0.3),
                      Inches(2.6), Inches(0.4))
        pt = tft.paragraphs[0]
        pt.alignment = PP_ALIGN.RIGHT
        _run(pt, "ANSWER KEY", size=14, color=ACCENT, bold=True)

    answers = s.get("answers") or []
    # The answer version packs a lot in, so it starts higher and sits tighter.
    top = Inches(1.75) if show_answers else Inches(1.9)
    _, tf = _box(slide, MARGIN, top, SLIDE_W - 2 * MARGIN, Inches(5.2))
    first = True
    for i, q in enumerate(s["items"], 1):
        p = tf.paragraphs[0] if first else tf.add_paragraph()
        first = False
        p.space_after = Pt(4 if show_answers else 14)
        if show_answers:
            p.line_spacing = 0.9
        _run(p, f"{i}.  ", size=22, color=ACCENT, bold=True)
        _richrun(p, q, size=22, color=INK)
        # Answer runs inline on the same line; hanging indent keeps a wrap aligned.
        if show_answers and i - 1 < len(answers):
            _hanging_indent(p, int(Inches(0.42)))
            _run(p, "   ", size=20, color=INK)
            _richrun(p, answers[i - 1], size=20, color=ANSWER, bold=True)
    _footer(slide, source)


def render_table(slide, s, source):
    """A classification table: a bold label column beside a description (and
    optional examples), a light divider between the columns and a rule between
    rows — a Harvey-style comparison of a handful of kinds."""
    _bg(slide)
    _heading(slide, s["heading"])
    if s.get("columns"):
        _grid_table(slide, s)
        _footer(slide, source)
        return
    rows = s["rows"]
    top = Inches(2.25)
    row_h = min(Inches(1.4), int((Inches(6.8) - top) / len(rows)))
    label_w = Inches(2.7)
    gap = Inches(0.45)
    desc_left = MARGIN + label_w + gap
    desc_w = SLIDE_W - MARGIN - desc_left
    div_x = MARGIN + label_w + Inches(0.225)
    _line(slide, div_x, top + Inches(0.05),
          div_x, top + row_h * len(rows) - Inches(0.1), color=MUTED, width=Pt(1))
    for i, r in enumerate(rows):
        y = top + row_h * i
        _, tfl = _box(slide, MARGIN, y, label_w, row_h)
        tfl.vertical_anchor = MSO_ANCHOR.MIDDLE
        _run(tfl.paragraphs[0], r["label"], size=27, color=ACCENT, bold=True, font=HEAD_FONT)
        _, tfd = _box(slide, desc_left, y, desc_w, row_h)
        tfd.vertical_anchor = MSO_ANCHOR.MIDDLE
        _richrun(tfd.paragraphs[0], r["text"], size=21, color=INK, font=BODY_FONT)
        if r.get("examples"):
            pe = tfd.add_paragraph()
            pe.space_before = Pt(5)
            _richrun(pe, r["examples"], size=17, color=MUTED, italic=True, font=BODY_FONT)
        if i < len(rows) - 1:
            _rule(slide, y + row_h, left=MARGIN, width=SLIDE_W - 2 * MARGIN,
                  thickness=Pt(0.75), color=MUTED)
    _footer(slide, source)


def _grid_table(slide, s):
    """A table slide with "columns": a header row, then rows of cells.  A row
    with a "label" opens a group (a heavier rule above it); rows without one
    continue the group above — e.g. a declension, person by person.  The second
    column is a muted italic sub-label unless "subColumn": false."""
    cols, rows = s["columns"], s["rows"]
    total = SLIDE_W - 2 * MARGIN
    widths = s.get("widths") or [1] * len(cols)
    ws = [int(total * w / sum(widths)) for w in widths]
    xs = [MARGIN]
    for w in ws[:-1]:
        xs.append(xs[-1] + w)
    top, hh = Inches(2.05), Inches(0.45)
    row_h = min(Inches(0.62), int((Inches(6.85) - top - hh) / len(rows)))
    for x, w, h in zip(xs, ws, cols):
        _, tf = _box(slide, x, top, w, hh)
        _run(tf.paragraphs[0], h.upper(), size=14, color=ACCENT, bold=True)
    _rule(slide, top + hh, left=MARGIN, width=total, thickness=Pt(1.5), color=MUTED)
    y = top + hh + Inches(0.04)
    for i, r in enumerate(rows):
        if r.get("label") and i:
            _rule(slide, y, left=MARGIN, width=total, thickness=Pt(1.25), color=MUTED)
        cells = [r.get("label", "")] + r["cells"]
        for j, (x, w, c) in enumerate(zip(xs, ws, cells)):
            _, tf = _box(slide, x, y, w, row_h)
            tf.vertical_anchor = MSO_ANCHOR.MIDDLE
            if j == 0:
                _run(tf.paragraphs[0], c, size=23, color=ACCENT, bold=True, font=HEAD_FONT)
            elif j == 1 and s.get("subColumn", True):
                _richrun(tf.paragraphs[0], c, size=18, color=MUTED, italic=True, font=BODY_FONT)
            else:
                _richrun(tf.paragraphs[0], c, size=22, color=INK, font=BODY_FONT)
        y += row_h


# A layout slide: a model page or envelope drawn to scale-ish, each part set where Harvey places it.
# Frame and item geometry is shared with preview.py (inches on the 13.333 x 7.5 slide).
LAYOUT_FRAMES = {"page": (0.9, 2.05, 8.6, 5.05), "envelope": (0.9, 2.15, 8.4, 4.6)}


def render_layout(slide, s, source):
    """A model letter or superscription:  "frame" ("page" | "envelope") and "items", each
    {"text" (lines split on newline), "x", "y" (fractions of the frame), "label"?} or
    {"stamp": true, "x", "y"}.  Labels stand in the column right of the frame, level with
    their part, as Harvey labels his model letter."""
    _bg(slide)
    _heading(slide, s["heading"])
    fx, fy, fw, fh = LAYOUT_FRAMES[s.get("frame", "page")]
    frame = slide.shapes.add_shape(1, Inches(fx), Inches(fy), Inches(fw), Inches(fh))
    frame.fill.background()
    frame.line.color.rgb = MUTED
    frame.line.width = Pt(1.25)
    frame.shadow.inherit = False
    for it in s["items"]:
        x, y = fx + fw * it["x"], fy + fh * it["y"]
        if it.get("stamp"):
            st = slide.shapes.add_shape(1, Inches(x), Inches(y), Inches(0.75), Inches(0.85))
            st.fill.background()
            st.line.color.rgb = ACCENT
            st.line.width = Pt(1)
            st.shadow.inherit = False
            _, tf = _box(slide, Inches(x), Inches(y + 0.25), Inches(0.75), Inches(0.4))
            tf.paragraphs[0].alignment = PP_ALIGN.CENTER
            _run(tf.paragraphs[0], "STAMP", size=10, color=MUTED, bold=True)
        else:
            lines = it["text"].split("\n")
            _, tf = _box(slide, Inches(x), Inches(y), Inches(fx + fw - x - 0.15), Inches(0.36 * len(lines)))
            for k, line in enumerate(lines):
                _richrun(tf.paragraphs[0] if k == 0 else tf.add_paragraph(), line, size=17,
                         color=INK, italic=True)
        if it.get("label"):
            _, tl = _box(slide, Inches(fx + fw + 0.3), Inches(y), Inches(13.333 - 0.9 - fx - fw - 0.3), Inches(0.4))
            _run(tl.paragraphs[0], it["label"].upper(), size=13, color=ACCENT, bold=True)
    _footer(slide, source)


def render_analysis(slide, s, source):
    """A single teaching slide: each sentence's diagram beside a note naming how
    its pronouns function — no prompt/answer split."""
    _bg(slide)
    _heading(slide, s["heading"])
    y = Inches(1.95)
    if s.get("intro"):
        _, tfi = _box(slide, MARGIN, Inches(1.75), SLIDE_W - 2 * MARGIN, Inches(0.55))
        _run(tfi.paragraphs[0], s["intro"], size=18, color=MUTED, italic=True)
        y = Inches(2.5)
    rows = s["rows"]
    heights = [sum(_row_h(m) for m in r["members"]) if r.get("members") else _row_h(r)
               for r in rows]
    avail = Inches(6.8) - y
    if sum(heights) > avail:
        heights = [int(h * avail / sum(heights)) for h in heights]
    # The note column sits right of the widest diagram (phrases can run long).
    def diag_w(r):
        if r.get("members"):
            return max(_divider_x(m) for m in r["members"]) + max(
                diag_w(m) - _divider_x(m) for m in r["members"])
        mods = (r.get("smod"), r.get("pmod"), r.get("omod"))
        slots = _slot_layout(r["s"], r.get("p", ""), r.get("o"), r.get("c"), r.get("sappo"), *mods)
        shift = _clause_shift(r["s"], r.get("p", ""), r.get("o"), r.get("c"), r.get("sappo"),
                              {k: r.get(k + "clause") for k in "spo"}, mods)
        right = max(l + w for l, w in slots.values()) + (_oappo_w(r.get("oappo")) if r.get("o") else 0)
        # Word modifiers stepping right from under a slot can run past its end.
        for k, (l, w) in slots.items():
            ms = _mlist({"s": r.get("smod"), "p": r.get("pmod"), "o": r.get("omod")}.get(k))
            if ms and all(isinstance(m, str) for m in ms) and not (k == "p" and _plan_pmods(r.get("o"), ms, r.get("omod"))):
                right = max(right, l + w / 2 + _mods_right(0, ms))
        return _interj_w(r) + shift + right
    note_x = max(MARGIN + Inches(5.3), MARGIN + Inches(0.55) + max(diag_w(r) for r in rows))
    note_w = SLIDE_W - MARGIN - note_x
    r0 = rows[0]
    if len(rows) == 1 and r0.get("parse"):
        # A parsing model: the diagram, then the sentence and a table of the words' properties.
        if r0.get("members"):
            _draw_members(slide, MARGIN + Inches(0.2), y + Inches(0.1), r0)
        else:
            _draw_row(slide, MARGIN + Inches(0.2), y + Inches(0.1), r0)
        ny = y + heights[0] - Inches(0.2)
        _, tfs = _box(slide, MARGIN, ny, SLIDE_W - 2 * MARGIN, Inches(0.5))
        _richrun(tfs.paragraphs[0], r0["sentence"], size=20, color=ACCENT, bold=True)
        end = _parse_table(slide, ny + Inches(0.6), r0["parse"], r0.get("parseAs", "noun"))
        if r0.get("note"):
            _, tfn = _box(slide, MARGIN, end + Inches(0.12), SLIDE_W - 2 * MARGIN, Inches(0.5))
            _richrun(tfn.paragraphs[0], r0["note"], size=17, color=INK)
        return
    if len(rows) == 1 and note_w < Inches(5.0):
        # Too wide to share the row:  the note goes beneath the diagram, across the slide.
        if r0.get("members"):
            _draw_members(slide, MARGIN + Inches(0.2), y + Inches(0.1), r0)
        else:
            _draw_row(slide, MARGIN + Inches(0.2), y + Inches(0.1), r0)
        ny = y + heights[0] - Inches(0.2)   # row heights carry a margin below the diagram
        _, tfn = _box(slide, MARGIN, ny, SLIDE_W - 2 * MARGIN, Inches(6.95) - ny)
        ps = tfn.paragraphs[0]
        ps.space_after = Pt(4)
        _richrun(ps, r0["sentence"], size=17 if r0.get("note") else 15, color=ACCENT, bold=True)
        if r0.get("note"):
            _richrun(tfn.add_paragraph(), r0["note"], size=14 if len(r0["note"]) > 500 else 16, color=INK)
        _footer(slide, source)
        return
    top = y
    big = len(rows) == 1      # a lone model gets the room to read at a distance
    for r, row_h in zip(rows, heights):
        if r.get("members"):
            _draw_members(slide, MARGIN + Inches(0.2), top + Inches(0.1), r)
        else:
            _draw_row(slide, MARGIN + Inches(0.2), top + Inches(0.1), r)
        if big:
            # A lone model's note runs down from the top, its size set by its length.
            _, tfn = _box(slide, note_x, top - Inches(0.1), note_w, Inches(6.85) - top)
            n = len(r["note"])
            nsize, ssize = (18, 20) if n <= 450 else (16, 18) if n <= 650 else (14, 17)
        else:
            _, tfn = _box(slide, note_x, top - Inches(0.1), note_w, row_h)
            tfn.vertical_anchor = MSO_ANCHOR.MIDDLE
            nsize, ssize = 15, 17
        if r.get("sentence"):
            ps = tfn.paragraphs[0]
            ps.space_after = Pt(5)
            _richrun(ps, r["sentence"], size=ssize, color=ACCENT, bold=True)
            _richrun(tfn.add_paragraph(), r["note"], size=nsize, color=INK)
        else:
            _richrun(tfn.paragraphs[0], r["note"], size=16, color=INK)
        top += row_h
    _footer(slide, source)


# A parsing model's table (an analysis row's "parse"): Harvey's order of parsing, one column per step.
# The row's "parseAs" picks the part of speech (default noun); widths in inches, summing to 11.7.
PARSE_SETS = {
    "noun": (("Noun", 1.6), ("Class", 1.25), ("Gender", 1.5), ("Person", 1.2), ("Number", 1.3),
             ("Case", 3.95), ("Rule", 0.9)),          # the case column carries its reason
    "pronoun": (("Pronoun", 1.45), ("Class", 1.55), ("Antecedent", 1.65), ("Gender", 1.45),
                ("Person", 1.0), ("Number", 1.15), ("Case", 2.4), ("Rule", 1.05)),
    "adjective": (("Adjective", 1.75), ("Class", 1.75), ("Compared", 3.6), ("Degree", 1.55),
                  ("Belongs to", 1.95), ("Rule", 1.1)),
    "verb": (("Verb", 1.35), ("Class", 1.05), ("Principal parts", 2.05), ("Kind", 1.3),
             ("Voice", 0.95), ("Mode", 1.25), ("Tense", 1.05), ("Person, number", 1.7), ("Rule", 1.0)),
    "participle": (("Participle", 2.2), ("Kind", 2.6), ("Belongs to", 4.6), ("Rule", 2.3)),
    "adverb": (("Adverb", 1.9), ("Class", 2.0), ("Compared", 3.6), ("Modifies", 2.8), ("Rule", 1.4)),
    "preposition": (("Preposition", 2.3), ("Object", 2.6), ("Relates it to", 4.6), ("Rule", 2.2)),
    "conjunction": (("Conjunction", 2.3), ("Class", 2.6), ("Connects", 4.6), ("Rule", 2.2)),
    "interjection": (("Interjection", 2.6), ("Emotion", 6.9), ("Rule", 2.2)),
}


def _parse_table(slide, top, rows, kind="noun"):
    PARSE_COLS, PARSE_W = zip(*PARSE_SETS[kind])
    xs = [MARGIN]
    for w in PARSE_W:
        xs.append(xs[-1] + Inches(w))
    hh, rh1, line = Inches(0.42), Inches(0.52), Inches(0.31)
    chw = Inches(0.118)        # approx width per character at 19pt

    def lines(cell, w):
        return max(1, -(-len(re.sub(r"\*", "", cell)) * chw // int(Inches(w) - Inches(0.15))))
    for x, h in zip(xs, PARSE_COLS):
        _, tf = _box(slide, x, top, Inches(2), hh)
        _run(tf.paragraphs[0], h.upper(), size=13, color=ACCENT, bold=True)
    _rule(slide, top + hh, left=MARGIN, width=xs[-1] - MARGIN, thickness=Pt(1.25), color=MUTED)
    y = top + hh + Inches(0.06)
    for row in rows:
        rh = rh1 + line * (max(lines(c, w) for c, w in zip(row, PARSE_W)) - 1)
        for j, (x, cell) in enumerate(zip(xs, row)):
            _, tf = _box(slide, x, y, Inches(PARSE_W[j]), rh)
            tf.vertical_anchor = MSO_ANCHOR.MIDDLE
            _richrun(tf.paragraphs[0], cell, size=19, color=ACCENT if j == 0 else INK, bold=j == 0)
        _rule(slide, y + rh, left=MARGIN, width=xs[-1] - MARGIN, thickness=Pt(0.5), color=MUTED)
        y += rh
    return y


def _row_h(r):
    """Vertical room for one analysis diagram: a hanging clause needs a second
    baseline, a phrase a deeper drop, a fork or pedestal its reach above."""
    clause = any(r.get(k) for k in ("sclause", "pclause", "oclause"))
    phrase = _has_phrase(r.get("smod"), r.get("pmod"), r.get("omod"))
    h = (Inches(2.2) + (PHRASE_CLEAR if phrase else 0) if clause
         else Inches(2.0) if phrase
         else Inches(1.5))
    # Deep modifiers (a word's own modifier, a clause hung on a phrase) need more.
    deep = max(_mods_depth(r.get(k)) for k in ("smod", "pmod", "omod"))
    if clause:
        drop = CLAUSE_DROP + (PHRASE_CLEAR if phrase else 0)
        deep = max(deep, *(drop + _clause_depth(r[k]) for k in ("sclause", "pclause", "oclause")
                           if r.get(k)))
    h = max(h, int(Inches(0.30) + deep + Inches(0.3)))
    if r.get("interj"):
        h += INTERJ_RISE
    return h + max(2 * _reach(r.get(k)) + (_up(r.get(k)) if _is_ncl(r.get(k)) else 0)
                   for k in "spo")


# Harvey: an interjection "may be placed before and a little above the first
# words in a diagram" — on its own short line, apart from the proposition.
INTERJ_RISE = int(Inches(0.36))


def _interj_w(r):
    return _slot_w(r["interj"]) + int(Inches(0.1)) if r.get("interj") else 0


def _draw_row(slide, left, top, r):
    iw = _interj_w(r)
    if iw:
        top += INTERJ_RISE
        y = int(top + Inches(0.30) + max(_up(r.get(k)) for k in "spo") - INTERJ_RISE)
        w = _slot_w(r["interj"])
        _line(slide, int(left), y, int(left + w), y)
        _diag_word(slide, int(left), y, w, r["interj"])
        left += iw
    _draw_diagram(slide, left, top, r["s"], r.get("p", ""), r.get("o"), r.get("c"),
                  smod=r.get("smod"), pmod=r.get("pmod"), omod=r.get("omod"),
                  sappo=r.get("sappo"), sclause=r.get("sclause"),
                  pclause=r.get("pclause"), oclause=r.get("oclause"), oappo=r.get("oappo"))


def _divider_x(r):
    """x of a diagram's subject-predicate divider, relative to its left."""
    mods = (r.get("smod"), r.get("pmod"), r.get("omod"))
    slots = _slot_layout(r["s"], r.get("p", ""), r.get("o"), r.get("c"), r.get("sappo"), *mods)
    shift = _clause_shift(r["s"], r.get("p", ""), r.get("o"), r.get("c"), r.get("sappo"),
                          {k: r.get(k + "clause") for k in "spo"}, mods)
    return _interj_w(r) + shift + slots["c" if r.get("c") else "p"][0]


def _draw_members(slide, left, top, r):
    """A compound sentence: each member on its own baseline, the members'
    subject-predicate dividers lined up, joined by a dashed line with the
    connective written beside it (Harvey sets the connective between them)."""
    members = r["members"]
    dx = max(_divider_x(m) for m in members)
    y, bases = top, []
    for m in members:
        _draw_row(slide, left + dx - _divider_x(m), y, m)
        bases.append(y + Inches(0.30) + max(_up(m.get(k)) for k in "spo"))
        y += _row_h(m)
    x = int(left + dx)
    for b1, b2 in zip(bases, bases[1:]):
        _line(slide, x, int(b1 + Inches(0.13)), x, int(b2 - Inches(0.26)), dashed=True)
        cj = r.get("conj", "and")
        _diag_word(slide, int(x - _slot_w(cj) - Inches(0.04)), int(b2 - Inches(0.62)),
                   _slot_w(cj), cj)


def render_grid(slide, s, source):
    """A review grid: one sentence across the top, then a card per kind (label,
    definition, and its words from that sentence), four to a row."""
    _bg(slide)
    _heading(slide, s["heading"])
    _, tfi = _box(slide, MARGIN, Inches(1.9), SLIDE_W - 2 * MARGIN, Inches(0.6))
    pi = tfi.paragraphs[0]
    pi.alignment = PP_ALIGN.CENTER
    _richrun(pi, s["intro"], size=24, color=INK, italic=True)
    cells, cols, gap = s["cells"], 4, Inches(0.3)
    cw = int((SLIDE_W - 2 * MARGIN - gap * (cols - 1)) / cols)
    ch = Inches(2.0)
    for i, c in enumerate(cells):
        x = MARGIN + (i % cols) * (cw + gap)
        y = Inches(2.7) + (i // cols) * (ch + Inches(0.25))
        _rule(slide, y, left=x, width=cw, thickness=Pt(2), color=ACCENT)
        _, tf = _box(slide, x, y + Inches(0.08), cw, ch - Inches(0.08))
        _run(tf.paragraphs[0], c["label"], size=25, color=ACCENT, bold=True, font=HEAD_FONT)
        pt = tf.add_paragraph()
        pt.space_before = Pt(4)
        _richrun(pt, c["text"], size=17, color=INK)
        pe = tf.add_paragraph()
        pe.space_before = Pt(6)
        _richrun(pe, c["example"], size=20, color=ANSWER, bold=True, italic=True)


RENDERERS = {
    "title": render_title,
    "definition": render_definition,
    "concept": render_concept,
    "practice": render_practice,
    "questions": render_questions,
    "table": render_table,
    "analysis": render_analysis,
    "grid": render_grid,
    "layout": render_layout,
}


def build(lesson_path: Path, theme_name="light") -> Path:
    apply_theme(get_theme(theme_name))
    data = json.loads(lesson_path.read_text())
    source = data.get("source", "")

    prs = Presentation()
    prs.slide_width = SLIDE_W
    prs.slide_height = SLIDE_H

    for s in expand(data["slides"]):
        slide = _blank(prs)
        RENDERERS[s["type"]](slide, s, source)
        # A practice/questions slide with answers is followed by an "Answer Key" slide.
        if s["type"] == "practice" and s.get("answers"):
            render_practice(_blank(prs), s, source, show_answers=True)
        elif s["type"] == "questions" and s.get("answers"):
            render_questions(_blank(prs), s, source, show_answers=True)

    out_dir = Path(__file__).resolve().parent / "build"
    out_dir.mkdir(exist_ok=True)
    suffix = "" if theme_name == "light" else f"-{theme_name}"
    out_path = out_dir / f"{numbered_stem(data['lesson'], suffix)}.pptx"
    prs.save(str(out_path))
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
