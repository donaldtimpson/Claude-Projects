/** Font-size fitting for thumbnail hooks. Pure: the caller supplies `measure`. */

export type Measure = (text: string, px: number) => { w: number; h: number };
export type FitOpts = { max: number; min: number; measure: Measure; maxLines?: number };

/** Greedy word wrap at `px` into lines no wider than `w`; null if a single word overflows. */
export function wrapWords(words: string[], w: number, px: number, measure: Measure): string[] | null {
  const lines: string[] = [];
  let cur = "";
  for (const word of words) {
    const next = cur ? `${cur} ${word}` : word;
    if (measure(next, px).w <= w) {
      cur = next;
    } else {
      if (!cur) return null; // the word alone is too wide
      lines.push(cur);
      if (measure(word, px).w > w) return null;
      cur = word;
    }
  }
  if (cur) lines.push(cur);
  return lines;
}

/** A token made only of operator symbols (=, ≠, →, +, …). */
const OPERATOR = /^[=≠<>≤≥≈≡+\-−×·÷→←↔⇒⇔∈∉⊂⊆∪∩]+$/u;

/** Words to wrap, with each operator glued to its neighbours so "x = 5t²" stays whole. */
export function wrapUnits(text: string): string[] {
  const units: string[] = [];
  let glueNext = false;
  for (const w of text.trim().split(/\s+/).filter(Boolean)) {
    if (OPERATOR.test(w) && units.length > 0) {
      units[units.length - 1] += ` ${w}`;
      glueNext = true;
    } else if (glueNext) {
      units[units.length - 1] += ` ${w}`;
      glueNext = OPERATOR.test(w);
    } else {
      units.push(w);
      glueNext = OPERATOR.test(w);
    }
  }
  return units;
}

/** Largest integer size in [min, max] at which the text wraps into ≤3 lines inside the box. */
export function fitHook(
  text: string,
  box: { w: number; h: number },
  opts: FitOpts,
): { px: number; lines: string[] } | null {
  const words = wrapUnits(text);
  const maxLines = opts.maxLines ?? 3;
  for (let px = Math.floor(opts.max); px >= opts.min; px--) {
    const lines = wrapWords(words, box.w, px, opts.measure);
    if (!lines || lines.length > maxLines) continue;
    const m = opts.measure(lines.join("\n"), px);
    if (m.w <= box.w && m.h <= box.h) return { px, lines };
  }
  return null;
}

/** Largest size that fits on ≤3 lines; `null` if not even `min` fits. */
export function fitFontSize(
  words: string,
  box: { w: number; h: number },
  opts: { max: number; min: number; measure: Measure },
): number | null {
  return fitHook(words, box, opts)?.px ?? null;
}
