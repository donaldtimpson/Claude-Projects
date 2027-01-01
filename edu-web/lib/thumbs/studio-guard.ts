// Request guard for the Studio A/B automation (scripts/thumbs/studio-ab.ts).
// Every request the Studio page makes goes through isAllowedRequest via
// page.route("**/*"); a false answer aborts the request before it leaves the
// browser.
//
//   readonly  — reads (GET, and the POSTs Studio uses to read) pass; anything
//               that could change the channel is aborted.
//   create-ab — readonly, plus ONLY the pinned requests the A/B dialog needs:
//               the thumbnail image upload (init + resumable data leg), and a
//               metadata_update whose body is nothing but a thumbnail-only
//               initializeExperiment.

export type GuardMode = "readonly" | "create-ab";

/** URLs that write. Blocked in both modes unless they are a pinned request. */
const MUTATING: RegExp[] = [
  /youtubei\/v1\/video_manager\/metadata_update/,
  /youtubei\/v1\/video_editor\/edit_video/,
  /youtubei\/v1\/creator\/update/,
  /youtubei\/v1\/upload/,
  /\/\/upload\.youtube\.com\//,
  /experiment|thumbnail/i,
];

// Pinned request endpoints (host + path, query ignored, exact match).
//
// THUMBNAIL_UPLOAD_PATH — OBSERVED 2026-12-31 (dry run on L1Cdz0pCc84, readonly
// guard, scripts/thumbs/.cache/studio/L1Cdz0pCc84-2027-01-01T00-50-26-456Z-requests.jsonl):
// choosing a file for an A/B thumbnail slot immediately POSTs the image (Scotty
// resumable upload, retried while blocked) to this URL. It stores a temporary
// blob and returns an encryptedScottyResourceId; nothing is attached to the
// video until the experiment is created. Also the `thumbnailsScottyUrl` in
// Studio's JS config.
export const THUMBNAIL_UPLOAD_PATH = "upload.youtube.com/upload/studiothumbnail";
//
// THUMBNAIL_UPLOAD_DATA_PATH — OBSERVED 2026-12-31 (dry run on L1Cdz0pCc84,
// .cache/studio/L1Cdz0pCc84-2027-01-01T00-58-10-772Z-requests.jsonl): the
// init POST above answers with an upload URL and the image bytes then go to
// https://upload.youtube.com/?authuser&upload_id&upload_protocol=resumable&origin.
// Allowed only with an upload_id and upload_protocol=resumable; the script
// further requires that upload_id to have been issued by a studiothumbnail init.
export const THUMBNAIL_UPLOAD_DATA_PATH = "upload.youtube.com/";
//
// EXPERIMENT_CREATE_PATH — NOT observed on the wire (that needs Set test, which a
// dry run never presses). Pinned 2026-12-31 from Studio's own JS bundle (read
// only): the Details form builder puts `videoCreatorExperiment:
// {initializeExperiment:{experimentArms, enableThumbnailP13n}}` into the same
// `video_manager/metadata_update` request that carries title/description
// edits (methodId youtubei.video_manager.metadata_update). Because that
// endpoint can also change titles, descriptions and visibility, it is allowed
// only when experimentBodyProblems() finds nothing wrong with the body.
export const EXPERIMENT_CREATE_PATH = "studio.youtube.com/youtubei/v1/video_manager/metadata_update";

/** Top-level keys a creation body may carry; anything else (title, description, privacy…) blocks it. */
const CREATE_BODY_KEYS = new Set(["context", "encryptedVideoId", "videoReadMask", "flowType", "videoCreatorExperiment"]);
const INIT_KEYS = new Set(["experimentArms", "enableThumbnailP13n", "isFromAskStudioAbTestCard"]);
/** A thumbnail arm is the current image (imageName) or an uploaded one (scottyImage). No title. */
const ARM_KEYS = new Set(["imageName", "scottyImage"]);

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

function pathOf(url: string): string {
  try {
    const u = new URL(url);
    return u.host + u.pathname;
  } catch {
    return url.split("?")[0].replace(/^https?:\/\//, "");
  }
}

export function isMutating(url: string): boolean {
  return MUTATING.some((re) => re.test(url));
}
export function isThumbnailUpload(url: string): boolean {
  return pathOf(url) === THUMBNAIL_UPLOAD_PATH;
}
/** The upload_id of a Scotty resumable data request to upload.youtube.com/, else null. */
export function uploadIdOf(url: string): string | null {
  try {
    const u = new URL(url);
    if (u.host + u.pathname !== THUMBNAIL_UPLOAD_DATA_PATH) return null;
    if (u.searchParams.get("upload_protocol") !== "resumable") return null;
    return u.searchParams.get("upload_id") || null;
  } catch {
    return null;
  }
}
export function isExperimentCreate(url: string): boolean {
  return pathOf(url) === EXPERIMENT_CREATE_PATH;
}

const isObj = (v: unknown): v is Record<string, unknown> => Boolean(v) && typeof v === "object" && !Array.isArray(v);

/**
 * Why a metadata_update body is not a pure thumbnail-only A/B test creation
 * (empty = it is). With videoId, the body must also name that video.
 */
export function experimentBodyProblems(body: string | null | undefined, videoId?: string): string[] {
  if (!body) return ["no body"];
  let j: unknown;
  try { j = JSON.parse(body); } catch { return ["body is not JSON"]; }
  if (!isObj(j)) return ["body is not an object"];
  const p: string[] = [];
  const extra = Object.keys(j).filter((k) => !CREATE_BODY_KEYS.has(k));
  if (extra.length) p.push(`unexpected fields: ${extra.join(",")}`);
  if (typeof j.encryptedVideoId !== "string") p.push("no encryptedVideoId");
  else if (videoId && j.encryptedVideoId !== videoId) p.push(`wrong video ${j.encryptedVideoId}`);
  const vce = j.videoCreatorExperiment;
  if (!isObj(vce)) return [...p, "no videoCreatorExperiment"];
  if (Object.keys(vce).join(",") !== "initializeExperiment") p.push(`experiment command ${Object.keys(vce).join(",")}`);
  const init = vce.initializeExperiment;
  if (!isObj(init)) return [...p, "no initializeExperiment"];
  const extraInit = Object.keys(init).filter((k) => !INIT_KEYS.has(k));
  if (extraInit.length) p.push(`unexpected initializeExperiment fields: ${extraInit.join(",")}`);
  if (init.enableThumbnailP13n !== undefined && init.enableThumbnailP13n !== false) p.push("enableThumbnailP13n (Dynamic Thumbnails)");
  const arms = init.experimentArms;
  if (!Array.isArray(arms) || arms.length < 2 || arms.length > 3) p.push(`experimentArms must be 2-3, got ${Array.isArray(arms) ? arms.length : "none"}`);
  else arms.forEach((a, i) => {
    const ks = isObj(a) ? Object.keys(a) : [];
    if (ks.length !== 1 || !ARM_KEYS.has(ks[0])) p.push(`arm ${i + 1} is not thumbnail-only (${ks.join(",") || "empty"})`);
  });
  return p;
}

export function isAllowedRequest(url: string, method: string, mode: GuardMode, body?: string | null): boolean {
  if (SAFE_METHODS.has(method.toUpperCase())) return true;
  if (!isMutating(url)) return true;
  if (mode !== "create-ab") return false;
  if (isThumbnailUpload(url) || uploadIdOf(url)) return true;
  if (isExperimentCreate(url)) return experimentBodyProblems(body).length === 0;
  return false;
}
