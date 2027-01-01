/** Signature geometry checks for a rendered 1280x720 thumbnail. Pure. */

export type Rect = { x: number; y: number; w: number; h: number };

/**
 * One rendered element: `ink` = text/graphics (must stay fully out of the
 * stamp zone); `subject` = a foreground person/bust, whose head (top 40%) must
 * stay out while the torso may run under the stamp (ruling R6).
 */
export type Placed = { name: string; kind: "ink" | "subject"; rect: Rect };

export const FRAME: Rect = { x: 0, y: 0, w: 1280, h: 720 };
/** YouTube's duration stamp: bottom-right 300x120. */
export const DURATION_ZONE: Rect = { x: 980, y: 600, w: 300, h: 120 };
const HEAD_FRACTION = 0.4;

export function headRect(r: Rect): Rect {
  return { x: r.x, y: r.y, w: r.w, h: r.h * HEAD_FRACTION };
}

function overlaps(a: Rect, b: Rect): boolean {
  return a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y;
}

/** Problems with the placed elements; empty means the signature rules hold. */
export function zoneViolations(items: Placed[], zone: Rect = DURATION_ZONE): string[] {
  const out: string[] = [];
  for (const { name, kind, rect } of items) {
    if (rect.w <= 0 || rect.h <= 0) continue;
    if (kind === "subject") {
      if (overlaps(headRect(rect), zone)) out.push(`${name} head reaches into the bottom-right duration-stamp zone`);
      continue; // a subject may bleed off the frame edges
    }
    if (overlaps(rect, zone)) out.push(`${name} reaches into the bottom-right duration-stamp zone`);
    if (rect.x < 0 || rect.y < 0 || rect.x + rect.w > FRAME.w || rect.y + rect.h > FRAME.h) out.push(`${name} leaves the frame`);
  }
  return out;
}
