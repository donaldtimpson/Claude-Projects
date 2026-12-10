"""Shared slides: a lesson slide {"type": "include", "ref": "<name>"} is replaced by
the slide (or list of slides) in content/grammar/shared/<name>.json, so a review
slide used across many lessons lives in one place. Both generators expand it."""

import json
from pathlib import Path

SHARED = Path(__file__).resolve().parents[3] / "content" / "grammar" / "shared"


def expand(slides):
    out = []
    for s in slides:
        if s.get("type") == "include":
            inc = json.loads((SHARED / f"{s['ref']}.json").read_text())
            out.extend(inc if isinstance(inc, list) else [inc])
        else:
            out.append(s)
    return out
