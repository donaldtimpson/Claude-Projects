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

/**
 * done: the ledger has an upload for the id, or it went public before
 * HAND_MADE_BEFORE. overdue: no upload and it is public or its publish time has
 * passed. pending: otherwise (still private, publish time ahead or unset).
 */
export function thumbnailStatus(v: UploadState, ledger: LedgerEntry[], now: Date): "done" | "pending" | "overdue" {
  if (ledger.some((e) => e.videoId === v.videoId)) return "done";
  if (v.privacy === "public" && v.publishedAt && new Date(v.publishedAt) < localMidnight(HAND_MADE_BEFORE)) return "done";
  if (v.privacy === "public") return "overdue";
  if (v.publishAt && new Date(v.publishAt) <= now) return "overdue";
  return "pending";
}

/** "Topic – Lecture 9 (Linear Algebra)" -> { course: "linalg", lecture: 9 }. */
export function parseLectureTitle(title: string): { course: CourseKey; lecture: number | null } {
  const num = title.match(/\b(?:lecture|lesson)\s+(\d+)\b/i);
  const paren = title.match(/\(([^()]+)\)\s*$/);
  const course = (paren && courseKeyFor(paren[1])) || courseKeyFor(title) || "standalone";
  return { course, lecture: num ? Number(num[1]) : null };
}
