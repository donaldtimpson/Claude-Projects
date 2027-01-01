/**
 * Where the hook may go on a classroom frame (1280x720 canvas). The classroom
 * template ranks these by how busy the frame is underneath; this module only
 * decides which are allowed. Candidates avoid the chip (top-left) and the
 * duration stamp (bottom-right 300x120).
 */

export type Box = { x: number; y: number; w: number; h: number };
export type HookCandidate = Box & { name: string; cls: string };

export const HOOK_CANDIDATES: HookCandidate[] = [
  { name: "rt", cls: "right top", x: 580, y: 100, w: 660, h: 330 },
  { name: "rm", cls: "right mid", x: 580, y: 240, w: 660, h: 330 },
  { name: "lt", cls: "top", x: 60, y: 100, w: 660, h: 330 },
  { name: "lb", cls: "bottom", x: 60, y: 350, w: 660, h: 340 },
];

/** Clearance kept around the face, px. */
export const FACE_PAD = 40;
/** A box narrowed to clear the face must stay at least this wide to hold a hook. */
export const MIN_HOOK_W = 420;

/** A face box given as fractions of the frame ([x, y, w, h], 16:9 frames) on the canvas. */
export function faceToCanvas(face: [number, number, number, number]): Box {
  const [x, y, w, h] = face;
  return { x: Math.round(x * 1280), y: Math.round(y * 720), w: Math.round(w * 1280), h: Math.round(h * 720) };
}

function overlaps(a: Box, b: Box): boolean {
  return a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h;
}

/**
 * The candidates whose hook stays clear of the face. A box that overlaps the
 * (padded) face is narrowed away from it (right-side boxes start after the face,
 * left-side boxes end before it) and dropped if that leaves less than MIN_HOOK_W.
 * An empty result means the frame cannot carry a hook: pick another frame.
 */
export function clearOfFace(cands: HookCandidate[], face: Box | null): HookCandidate[] {
  if (!face) return cands.map((c) => ({ ...c }));
  const f = { x: face.x - FACE_PAD, y: face.y - FACE_PAD, w: face.w + 2 * FACE_PAD, h: face.h + 2 * FACE_PAD };
  const out: HookCandidate[] = [];
  for (const c of cands) {
    if (!overlaps(c, f)) {
      out.push({ ...c });
      continue;
    }
    const right = c.cls.split(" ").includes("right");
    const x = right ? Math.max(c.x, f.x + f.w) : c.x;
    const end = right ? c.x + c.w : Math.min(c.x + c.w, f.x);
    const n = { ...c, x, w: end - x };
    if (n.w >= MIN_HOOK_W && !overlaps(n, f)) out.push(n);
  }
  return out;
}
