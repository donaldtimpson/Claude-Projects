// Request guard for the Studio A/B automation (scripts/thumbs/studio-ab.ts).
// Every request the browser context makes (all pages, service workers blocked)
// goes through isAllowedRequest via ctx.route("**/*"); a false answer aborts
// the request before it leaves the browser.
//
// GET/HEAD/OPTIONS always pass. Every other method is an ALLOW-LIST:
//   readonly  — only the read POSTs Studio was observed making (READ_POSTS,
//               SESSION_POSTS).
//               With allowThumbnailUpload (dry runs), also the pinned
//               thumbnail upload, so the A/B dialog can fill.
//   create-ab — READ_POSTS, the pinned thumbnail upload (init + the data leg of
//               an upload_id a studiothumbnail init issued), and a
//               metadata_update whose body is nothing but a thumbnail-only
//               initializeExperiment for the run's video.
// Anything else (metadata_update with any other content, edit_video,
// creator/update*, any unlisted youtubei POST, any non-GET to another host)
// is blocked.

export type GuardMode = "readonly" | "create-ab";

export type GuardContext = {
  /** The run's video. Required for create-ab to allow an experiment creation. */
  videoId?: string;
  /** upload_ids returned by studiothumbnail init responses this run. */
  issuedUploadIds?: ReadonlySet<string>;
  /** readonly only: let the pinned thumbnail upload through (dry runs). */
  allowThumbnailUpload?: boolean;
  /** Experiment creations already let through this run; only the first is ever allowed. */
  creationsStarted?: number;
};

/**
 * Read-only youtubei POSTs (host + path), pinned as literals from the request
 * logs of the 2026-12-31 dry runs on L1Cdz0pCc84 and XQolZDm7tTQ
 * (scripts/thumbs/.cache/studio/*-requests.jsonl). Each is a get/list/check
 * call, telemetry (log_event), or anti-abuse attestation (att/*, ars/grst).
 * `feedback` was also seen once per page load but is left out: it records
 * dismissals, and the page works without it.
 */
export const READ_POSTS: readonly string[] = [
  "studio.youtube.com/youtubei/v1/ars/grst",
  "studio.youtube.com/youtubei/v1/att/esr",
  "studio.youtube.com/youtubei/v1/att/get",
  "studio.youtube.com/youtubei/v1/creator/get_creator_communications",
  "studio.youtube.com/youtubei/v1/creator/get_creator_videos",
  "studio.youtube.com/youtubei/v1/creator/list_creator_playlists",
  "studio.youtube.com/youtubei/v1/crowdsourcing/get_video_translations",
  "studio.youtube.com/youtubei/v1/feature_eligibility/check_feature_rate_limit",
  "studio.youtube.com/youtubei/v1/get_creator_social_suggestions",
  "studio.youtube.com/youtubei/v1/get_survey",
  "studio.youtube.com/youtubei/v1/log_event",
  "studio.youtube.com/youtubei/v1/monetization/get_shopping_settings",
  "studio.youtube.com/youtubei/v1/notification/get_unseen_count",
  "studio.youtube.com/youtubei/v1/post/list_creator_posts",
  "studio.youtube.com/youtubei/v1/promotions/get_account",
  "studio.youtube.com/youtubei/v1/security/get_web_reauth_url",
];

/**
 * Non-youtubei POSTs every Studio page load makes, OBSERVED 2026-12-31 in the
 * dry run logged to .cache/studio/L1Cdz0pCc84-2027-01-01T01-08-05-509Z-requests.jsonl
 * (the first run with the allow-list guard, which blocked them). None can
 * change the channel: Google account session-cookie rotation (blocking it on
 * every run risks the profile's sign-in), the Web Anti-Abuse integrity token
 * (Studio may attach it to writes), and client telemetry.
 */
export const SESSION_POSTS: readonly string[] = [
  "accounts.youtube.com/RotateCookies",
  "jnn-pa.googleapis.com/$rpc/google.internal.waa.v1.Waa/GenerateIT",
  "play.google.com/log",
];

/**
 * Blocked, but not a safety violation: Studio sends these on every page load
 * (impression/dismissal feedback tokens), so the script logs them without
 * aborting a --live run. Still never let through.
 */
export const QUIET_BLOCKS: readonly string[] = ["studio.youtube.com/youtubei/v1/feedback"];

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
// init POST above answers with an upload URL (x-goog-upload-url) and the image
// bytes then go to
// https://upload.youtube.com/?authuser&upload_id&upload_protocol=resumable&origin.
// Allowed only for an upload_id a studiothumbnail init issued this run (so a
// video upload's data leg, same URL shape, is never let through).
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
/** isFromAskStudioAbTestCard: a boolean Studio's builder adds when the test starts from the Ask Studio card. */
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

export function isReadPost(url: string): boolean {
  const p = pathOf(url);
  return READ_POSTS.includes(p) || SESSION_POSTS.includes(p);
}
export function isQuietBlock(url: string): boolean {
  return QUIET_BLOCKS.includes(pathOf(url));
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

function isPinnedThumbnailUpload(url: string, method: string, g: GuardContext): boolean {
  if (isThumbnailUpload(url)) return method === "POST";
  const id = uploadIdOf(url);
  return Boolean(id && g.issuedUploadIds?.has(id)) && (method === "POST" || method === "PUT");
}

export function isAllowedRequest(url: string, method: string, mode: GuardMode, body?: string | null, g: GuardContext = {}): boolean {
  const m = method.toUpperCase();
  if (SAFE_METHODS.has(m)) return true;
  if (m === "POST" && isReadPost(url)) return true;
  if (mode === "readonly") return Boolean(g.allowThumbnailUpload) && isPinnedThumbnailUpload(url, m, g);
  if (isPinnedThumbnailUpload(url, m, g)) return true;
  if (m === "POST" && isExperimentCreate(url)) {
    return Boolean(g.videoId) && (g.creationsStarted ?? 0) === 0 && experimentBodyProblems(body, g.videoId).length === 0;
  }
  return false;
}
