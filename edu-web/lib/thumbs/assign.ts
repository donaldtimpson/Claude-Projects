import { timestampToSeconds } from "./chapters";
import { clearOfFace, faceToCanvas, HOOK_CANDIDATES } from "./hookbox";
import type { CourseKey, Layout, ThumbSpec } from "./spec";

/** Default layout: alternating classroom/concept for the live-lecture courses. */
export function defaultLayout(course: CourseKey, lecture: number | null): Layout {
  if (course === "philosophy" || course === "rome") return "art";
  if (course === "standalone") return "face";
  if (course === "phys2" || course === "linalg" || course === "grammar") {
    return lecture !== null && lecture % 2 === 1 ? "classroom" : "concept";
  }
  return "classroom";
}

const STOP_WORDS = new Set(["the", "a", "an", "of", "and", "&", "to", "in", "on", "for"]);

function words(s: string): string[] {
  return s
    .toLowerCase()
    .replace(/&/g, " ")
    .replace(/[^\p{L}\p{N}\s]/gu, " ")
    .split(/\s+/)
    .filter((w) => w && !STOP_WORDS.has(w));
}

const LATE_AFTER_SECONDS = 600;

export type ValidateContext = {
  title: string;
  chapters: { t: number; label: string }[] | null;
  assetExists: (p: string) => boolean;
};

/** Returns a list of problems with the spec; empty means valid. */
export function validateSpec(spec: ThumbSpec, ctx: ValidateContext): string[] {
  const errors: string[] = [];

  const hookWords = spec.hook.trim().split(/\s+/).filter(Boolean);
  if (hookWords.length > 4) errors.push(`hook has ${hookWords.length} words (max 4)`);
  const significant = words(spec.hook);
  const titleWords = new Set(words(ctx.title));
  if (significant.length > 0 && significant.every((w) => titleWords.has(w))) {
    errors.push("hook repeats the title");
  }

  // "0:00" names the lecture's main topic, so it needs no published chapter.
  const hookT = timestampToSeconds(spec.hookChapter);
  if (hookT !== 0) {
    if (!ctx.chapters) {
      errors.push("no published chapters");
    } else if (hookT === null || !ctx.chapters.some((c) => c.t === hookT)) {
      errors.push(`hookChapter ${spec.hookChapter} is not a chapter start`);
    } else if (hookT > LATE_AFTER_SECONDS && !spec.late) {
      errors.push("chapter starts after 10:00; mark late: true");
    }
  }

  const assets = [spec.frame, spec.cutout, spec.art].filter((p): p is string => !!p);
  for (const p of assets) {
    if (/(^|[\\/])(downloads|\.parity)[\\/]/.test(p)) {
      errors.push("asset path must not reference downloads/ or .parity/");
      break;
    }
  }
  for (const p of assets) {
    if (!/(^|[\\/])(downloads|\.parity)[\\/]/.test(p) && !ctx.assetExists(p)) {
      errors.push(`asset not found: ${p}`);
    }
  }

  if (spec.layout === "classroom" && !spec.frame) errors.push("classroom layout needs frame");
  if (spec.layout === "classroom" && spec.face && clearOfFace(HOOK_CANDIDATES, faceToCanvas(spec.face)).length === 0) {
    errors.push("the hook cannot clear the face on this frame; pick another frame");
  }
  if (spec.layout === "art" && !spec.art) errors.push("art layout needs art");
  if (spec.layout === "concept" && !spec.diagram && !(spec.tex && spec.tex.length > 0)) {
    errors.push("concept layout needs diagram or tex");
  }

  return errors;
}
