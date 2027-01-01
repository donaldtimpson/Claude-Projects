import type { LedgerEntry } from "./ledger";
import type { CourseKey } from "./spec";
import { courseKeyFor } from "./subjects";

/**
 * Videos that went public before this local date already carry Donald's
 * hand-made thumbnails; the automatic path starts with the next upload.
 */
export const HAND_MADE_BEFORE = "2027-01-02";

export type UploadState = {
  videoId: string;
  privacy: "private" | "unlisted" | "public";
  /** status.publishAt: the scheduled publish time of a private video. */
  publishAt?: string;
  /** snippet.publishedAt (for a public video, when it went public). */
  publishedAt?: string;
};

function localMidnight(ymd: string): Date {
  const [y, m, d] = ymd.split("-").map(Number);
  return new Date(y, m - 1, d);
}

export type ThumbnailStatus = "done" | "pending" | "overdue" | "skipped";

/**
 * done: the ledger has an upload for the id, or it went public before
 * HAND_MADE_BEFORE. overdue: no upload and it is public or its publish time has
 * passed. pending: scheduled (publishAt set), publish time still ahead.
 * skipped: private or unlisted with no publishAt (a draft, or kept off the public
 * channel on purpose): not scheduled, so no thumbnail is made.
 */
export function thumbnailStatus(v: UploadState, ledger: LedgerEntry[], now: Date): ThumbnailStatus {
  if (ledger.some((e) => e.videoId === v.videoId)) return "done";
  if (v.privacy === "public" && v.publishedAt && new Date(v.publishedAt) < localMidnight(HAND_MADE_BEFORE)) return "done";
  if (v.privacy === "public") return "overdue";
  if (!v.publishAt) return "skipped";
  if (new Date(v.publishAt) <= now) return "overdue";
  return "pending";
}

/**
 * The uploads (given newest first) that still need a thumbnail, with their status.
 * Covers every recent upload so a second upload scheduled close to the newest is not missed.
 * Done and skipped (not scheduled) uploads are left out.
 */
export function needingThumbnails(
  uploads: UploadState[],
  ledger: LedgerEntry[],
  now: Date,
): { videoId: string; status: "pending" | "overdue" }[] {
  const out: { videoId: string; status: "pending" | "overdue" }[] = [];
  for (const v of uploads) {
    const status = thumbnailStatus(v, ledger, now);
    if (status === "pending" || status === "overdue") out.push({ videoId: v.videoId, status });
  }
  return out;
}

/** "Topic – Lecture 9 (Linear Algebra)" -> { course: "linalg", lecture: 9 }. */
export function parseLectureTitle(title: string): { course: CourseKey; lecture: number | null } {
  const num = title.match(/\b(?:lecture|lesson)\s+(\d+)\b/i);
  const paren = title.match(/\(([^()]+)\)\s*$/);
  const course = (paren && courseKeyFor(paren[1])) || courseKeyFor(title) || "standalone";
  return { course, lecture: num ? Number(num[1]) : null };
}

/** Auto-caption VTT -> plaintext (same rules as scripts/fetch-transcripts.ts: no timings/tags, rolling lines once). */
export function vttToText(vtt: string): string {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of vtt.split("\n")) {
    const line = raw.trim();
    if (!line || line === "WEBVTT" || line.startsWith("Kind:") || line.startsWith("Language:")) continue;
    if (line.includes("-->") || /^\d\d:\d\d:\d\d\./.test(line)) continue;
    const cleaned = line
      .replace(/<[^>]+>/g, "")
      .replace(/&amp;/g, "&")
      .replace(/&lt;/g, "<")
      .replace(/&gt;/g, ">")
      .replace(/&#39;/g, "'")
      .replace(/&quot;/g, '"')
      .trim();
    if (!cleaned || seen.has(cleaned)) continue;
    seen.add(cleaned);
    out.push(cleaned);
  }
  return out.join(" ").replace(/\s+/g, " ").trim();
}

/** "<dir>/<id>.jpg", or "<dir>/<id>-N.jpg" (N = 2, 3, ...) if taken: an existing asset is never overwritten. */
export function freeAssetName(dir: string, id: string, exists: (rel: string) => boolean): string {
  let rel = `${dir}/${id}.jpg`;
  for (let n = 2; exists(rel); n++) rel = `${dir}/${id}-${n}.jpg`;
  return rel;
}
