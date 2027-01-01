import { describe, expect, it } from "vitest";
import { freeAssetName, HAND_MADE_BEFORE, needingThumbnails, parseLectureTitle, thumbnailStatus, vttToText } from "@/lib/thumbs/new-upload";
import { clearOfFace, faceToCanvas, HOOK_CANDIDATES } from "@/lib/thumbs/hookbox";
import type { LedgerEntry } from "@/lib/thumbs/ledger";
import { validateSpec } from "@/lib/thumbs/assign";

const NOW = new Date("2027-01-10T12:00:00Z");
const hoursFromNow = (h: number) => new Date(NOW.getTime() + h * 3600_000).toISOString();
const entry = (videoId: string): LedgerEntry => ({ videoId, sha256: "s", layout: "classroom", batch: "new", uploadedAt: "2027-01-09T00:00:00Z" });

describe("thumbnailStatus", () => {
  it("flags overdue: private, publishAt 1 h ago, no ledger entry", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "private", publishAt: hoursFromNow(-1) }, [], NOW)).toBe("overdue");
  });

  it("is pending for a scheduled video whose publish time is still ahead", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "private", publishAt: hoursFromNow(20) }, [], NOW)).toBe("pending");
  });

  it("is done when the ledger has an entry for the id", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "private", publishAt: hoursFromNow(-1) }, [entry("v")], NOW)).toBe("done");
  });

  it("is overdue for a public video with no ledger entry", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "public", publishedAt: hoursFromNow(-2) }, [], NOW)).toBe("overdue");
  });

  it(`is done for a public video published before ${HAND_MADE_BEFORE} (Donald's hand-made thumbnail)`, () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "public", publishedAt: "2026-12-10T22:15:47Z" }, [], NOW)).toBe("done");
  });

  it("is skipped for a private upload with no schedule (a draft: not scheduled)", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "private", publishedAt: "2026-12-31T10:00:00Z" }, [], NOW)).toBe("skipped");
  });

  it("is skipped for an unlisted upload with no schedule", () => {
    expect(thumbnailStatus({ videoId: "v", privacy: "unlisted", publishedAt: "2026-12-31T10:00:00Z" }, [], NOW)).toBe("skipped");
  });
});

describe("parseLectureTitle", () => {
  it("reads course and lecture from 'Topic – Lecture N (Course)'", () => {
    expect(parseLectureTitle("Cramer's Rule and the Geometry of Determinants – Lecture 10 (Linear Algebra)")).toEqual({ course: "linalg", lecture: 10 });
  });
  it("reads Grammar lessons", () => {
    expect(parseLectureTitle("The Noun in Depth – Lesson 11 (Grammar)")).toEqual({ course: "grammar", lecture: 11 });
  });
  it("falls back to standalone with no lecture number", () => {
    expect(parseLectureTitle("A talk about nothing")).toEqual({ course: "standalone", lecture: null });
  });
});

describe("clearOfFace (hook placement on an automatic classroom frame)", () => {
  const names = (c: { name: string }[]) => c.map((x) => x.name);
  const overlaps = (a: { x: number; y: number; w: number; h: number }, b: typeof a) =>
    a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h;

  it("keeps every candidate when there is no face", () => {
    expect(names(clearOfFace(HOOK_CANDIDATES, null))).toEqual(names(HOOK_CANDIDATES));
  });

  it("face on the right: the hook flips to the left side", () => {
    const face = { x: 900, y: 150, w: 140, h: 170 };
    const out = clearOfFace(HOOK_CANDIDATES, face);
    expect(out.length).toBeGreaterThan(0);
    for (const c of out) {
      expect(c.x + c.w).toBeLessThanOrEqual(face.x);
      expect(overlaps(c, face)).toBe(false);
    }
  });

  it("face on the left: the hook goes right", () => {
    const face = { x: 180, y: 160, w: 140, h: 170 };
    const out = clearOfFace(HOOK_CANDIDATES, face);
    expect(out.length).toBeGreaterThan(0);
    for (const c of out) expect(c.x).toBeGreaterThanOrEqual(face.x + face.w);
  });

  it("narrows a box that only clips the face instead of dropping it", () => {
    // Face just right of centre: the right boxes start at 580 and would clip it.
    const face = { x: 600, y: 150, w: 120, h: 150 };
    const out = clearOfFace(HOOK_CANDIDATES, face);
    const rt = out.find((c) => c.name === "rt");
    expect(rt).toBeDefined();
    expect(rt!.x).toBeGreaterThanOrEqual(face.x + face.w);
    expect(overlaps(rt!, face)).toBe(false);
  });

  it("rejects the frame (no candidates) when a big central face blocks both sides", () => {
    expect(clearOfFace(HOOK_CANDIDATES, { x: 380, y: 60, w: 520, h: 600 })).toEqual([]);
  });

  it("maps a frame-fraction face box onto the 1280x720 canvas", () => {
    expect(faceToCanvas([0.5, 0.25, 0.1, 0.2])).toEqual({ x: 640, y: 180, w: 128, h: 144 });
  });
});

describe("validateSpec with a face box", () => {
  const base = {
    videoId: "abcdefghijk", course: "phys1" as const, lecture: 3, layout: "classroom" as const,
    hook: "Shoot the monkey", hookChapter: "0:00", frame: "scripts/thumbs/assets/frames/x.jpg", batch: "new" as const,
  };
  const ctx = { title: "Projectiles – Lecture 3 (Physics I)", chapters: null, assetExists: () => true };

  it("accepts a face the hook can avoid", () => {
    expect(validateSpec({ ...base, face: [0.7, 0.2, 0.1, 0.2] }, ctx)).toEqual([]);
  });
  it("rejects a face that blocks every hook position", () => {
    expect(validateSpec({ ...base, face: [0.3, 0.08, 0.4, 0.85] }, ctx)).toContain("the hook cannot clear the face on this frame; pick another frame");
  });
});

describe("vttToText", () => {
  it("drops headers, timings and tags, and de-duplicates rolling cue lines", () => {
    const vtt = [
      "WEBVTT", "Kind: captions", "Language: en", "",
      "00:00:01.000 --> 00:00:03.000 align:start position:0%", "today<00:00:01.500><c> we</c> talk about nouns", "",
      "00:00:03.000 --> 00:00:05.000", "today we talk about nouns", "nouns &amp; their genders", "",
    ].join("\n");
    expect(vttToText(vtt)).toBe("today we talk about nouns nouns & their genders");
  });
});

describe("freeAssetName (--frame never overwrites a frame asset)", () => {
  it("uses <id>.jpg when free", () => {
    expect(freeAssetName("frames", "abc", () => false)).toBe("frames/abc.jpg");
  });
  it("takes the next free numbered name when <id>.jpg exists", () => {
    const taken = new Set(["frames/abc.jpg", "frames/abc-2.jpg"]);
    expect(freeAssetName("frames", "abc", (p) => taken.has(p))).toBe("frames/abc-3.jpg");
  });
});

describe("needingThumbnails (every recent upload, not just the newest)", () => {
  it("returns each pending or overdue upload, newest first, skipping done and unscheduled ones", () => {
    const uploads = [
      { videoId: "new", privacy: "private" as const, publishAt: hoursFromNow(20) },
      { videoId: "second", privacy: "private" as const, publishAt: hoursFromNow(-1) },
      { videoId: "ledgered", privacy: "public" as const, publishedAt: hoursFromNow(-30) },
      { videoId: "old", privacy: "public" as const, publishedAt: "2026-12-10T22:15:47Z" },
      { videoId: "draft", privacy: "private" as const, publishedAt: hoursFromNow(-3) },
    ];
    expect(needingThumbnails(uploads, [entry("ledgered")], NOW)).toEqual([
      { videoId: "new", status: "pending" },
      { videoId: "second", status: "overdue" },
    ]);
  });
  it("is empty when everything is done", () => {
    expect(needingThumbnails([{ videoId: "old", privacy: "public", publishedAt: "2026-12-10T22:15:47Z" }], [], NOW)).toEqual([]);
  });
});
