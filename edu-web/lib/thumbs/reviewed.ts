import crypto from "node:crypto";

// Binds what Donald approved on a review page to what later goes to YouTube.
//
// review-page.ts writes scripts/thumbs/.cache/review/<batch>/reviewed.json beside the
// page: { <docId>: <sha256 of the exact image shown for that option> }. upload.ts
// (batch lyceum) and studio-ab.ts (batch ab arms) refuse any image whose sha differs,
// so a re-render after the review can never go live unseen. The `new` batch (the
// /current-quiz auto path) has no review page and is exempt.
//
// Review db docs are { choice: "keep" | "swap", note }. choice "keep" = APPROVE the new
// render / arm (buttons "Use new" / "Use in test"); "swap" = redo it (button "Redo").

/** docId → sha256 (hex) of the image shown on the review page. */
export type ReviewManifest = Record<string, string>;

export const sha256Hex = (buf: Buffer | Uint8Array): string => crypto.createHash("sha256").update(buf).digest("hex");

/** Review-control doc id: <videoId> for lyceum, <videoId>-B / <videoId>-C for ab arms. */
export const reviewDocId = (videoId: string, arm?: string): string => (arm ? `${videoId}-${arm}` : videoId);

export type ReviewedImage = { docId: string; videoId: string; sha256: string };

/**
 * Problems that must stop an upload / A/B run, one line per image, naming the video.
 * Empty array = every image is byte-identical to what the review page showed.
 */
export function reviewProblems(manifest: ReviewManifest | null, images: ReviewedImage[], batch: string): string[] {
  if (!manifest) {
    return [`no review manifest for batch ${batch} (scripts/thumbs/.cache/review/${batch}/reviewed.json); build the review page first (review-page.ts --batch ${batch})`];
  }
  const out: string[] = [];
  for (const img of images) {
    const want = manifest[img.docId];
    if (!want) out.push(`${img.videoId}: ${img.docId} was never on the ${batch} review page; review it before it goes live`);
    else if (want !== img.sha256) {
      out.push(`${img.videoId}: ${img.docId} image differs from the one reviewed (${img.sha256.slice(0, 10)} now, ${want.slice(0, 10)} reviewed); rebuild the review page and get it approved again`);
    }
  }
  return out;
}

/** Ids approved on a review page: docs with choice "keep". Input is the exported db collection `review`. */
export function approvedIds(docs: { id: string; choice?: string }[]): string[] {
  return docs.filter((d) => d.choice === "keep").map((d) => d.id).sort();
}
