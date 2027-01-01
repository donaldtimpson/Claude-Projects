import type { Layout } from "./spec";

export type LedgerEntry = { videoId: string; sha256: string; layout: Layout; batch: string; uploadedAt: string };

export type Rendered = { videoId: string; file: string; sha256: string };
export type UploadItem = Rendered & { layout: Layout; batch: string };

/** thumbnails.set costs 50 quota units. */
export const UNITS_PER_UPLOAD = 50;
export const UPLOAD_URL = "https://www.googleapis.com/upload/youtube/v3/thumbnails/set";

/**
 * The renders to upload: approved ids only, skipping any whose latest ledger
 * entry already has the same sha (nothing changed), at most `cap` of them.
 */
export function planUploads<T extends Rendered>(rendered: T[], approved: Set<string>, ledger: LedgerEntry[], cap: number): T[] {
  const latest = new Map<string, LedgerEntry>();
  for (const e of ledger) {
    const prev = latest.get(e.videoId);
    if (!prev || e.uploadedAt >= prev.uploadedAt) latest.set(e.videoId, e);
  }
  return rendered.filter((r) => approved.has(r.videoId) && latest.get(r.videoId)?.sha256 !== r.sha256).slice(0, Math.max(0, cap));
}

/**
 * Ledger entries uploaded on `now`'s local calendar date, across all batches.
 * The cap's "day" is the machine's local day; the Data API quota resets at midnight
 * Pacific time. Same thing on a Pacific-time Mac; elsewhere the two days are offset,
 * and the 80/day cap (4,000 of 10,000 units) leaves room for that.
 */
export function uploadsToday(ledger: LedgerEntry[], now: Date): number {
  const day = (d: Date) => `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
  const today = day(now);
  return ledger.filter((e) => day(new Date(e.uploadedAt)) === today).length;
}

/** The daily cap minus what has already gone up today; never negative. */
export function remainingToday(cap: number, ledger: LedgerEntry[], now: Date): number {
  return Math.max(0, cap - uploadsToday(ledger, now));
}

export function isQuotaError(status: number, body: string): boolean {
  return status === 403 && (body.includes("quotaExceeded") || body.includes("dailyLimitExceeded"));
}

export type UploadDeps = {
  fetch: (url: string, init: RequestInit) => Promise<Response>;
  now: () => Date;
  appendLedger: (e: LedgerEntry) => void;
  readFile: (file: string) => Buffer;
  getToken: () => Promise<string>;
};

export type UploadResult = { uploaded: number; failed: string[]; quotaStopped: boolean };

/** Uploads in order. A ledger entry is written only after a confirmed 200; a quota error stops the whole run. */
export async function runUploads(items: UploadItem[], deps: UploadDeps): Promise<UploadResult> {
  const result: UploadResult = { uploaded: 0, failed: [], quotaStopped: false };
  if (items.length === 0) return result;
  const token = await deps.getToken();
  for (const item of items) {
    const res = await deps.fetch(`${UPLOAD_URL}?videoId=${encodeURIComponent(item.videoId)}`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}`, "Content-Type": "image/jpeg" },
      body: new Uint8Array(deps.readFile(item.file)),
    });
    if (res.status === 200) {
      deps.appendLedger({
        videoId: item.videoId, sha256: item.sha256, layout: item.layout, batch: item.batch, uploadedAt: deps.now().toISOString(),
      });
      result.uploaded++;
      continue;
    }
    const body = await res.text();
    if (isQuotaError(res.status, body)) {
      result.quotaStopped = true;
      break;
    }
    result.failed.push(item.videoId);
  }
  return result;
}
