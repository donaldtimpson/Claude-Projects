import "dotenv/config";
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { getAccessToken } from "../../lib/youtube-oauth";
import { defaultLayout } from "../../lib/thumbs/assign";
import { clearOfFace, faceToCanvas, HOOK_CANDIDATES } from "../../lib/thumbs/hookbox";
import type { LedgerEntry } from "../../lib/thumbs/ledger";
import { freeAssetName, needingThumbnails, parseLectureTitle, thumbnailStatus, vttToText, type ThumbnailStatus, type UploadState } from "../../lib/thumbs/new-upload";
import { exportCookies } from "./cookies";

// The automatic thumbnail step of /current-quiz, for new (scheduled) uploads.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/new-upload.ts --latest            # 10 newest uploads on the channel (3 units)
//   npx tsx scripts/thumbs/new-upload.ts --video <id>        # one video (1 unit)
//   npx tsx scripts/thumbs/new-upload.ts --captions <id>
//   npx tsx scripts/thumbs/new-upload.ts --frame <id> [--chapter m:ss ...]
//
// --latest / --video read the channel's own uploads with OAuth (channels.list ->
// uploads playlist -> playlistItems.list -> videos.list status,snippet), so a
// private / scheduled video is found too (the site sync is public-only). A video is
// { videoId, title, course, lecture, layout, status, privacy, publishAt }; --video
// prints one, --latest prints { newest, needsThumbnail: [every pending/overdue one
// among the 10 newest, newest first], skipped: [private/unlisted with no publishAt:
// "not scheduled, skipped"] } so two uploads scheduled close together are both caught. Both cache title/description in scripts/thumbs/.cache/videos.json for
// check-specs.ts and render.ts. status: done | pending | overdue | skipped (lib/thumbs/new-upload.ts).
//
// --frame downloads the video with pick.py, using cookies exported from the
// logged-in .yt-profile (refuses while a Studio script has that profile open;
// the cookie file is deleted straight after), takes the best candidate whose
// face leaves room for the hook, copies it to scripts/thumbs/assets/frames/<id>.jpg
// (or <id>-2.jpg, ... : an existing asset is never overwritten) with a sources.json
// row and prints { frame, face, t }. If no frame can be had it prints
// { fallback: "concept", reason } instead: use the concept layout.
//
// --captions fetches the auto-captions the same way (cookies, so private /
// scheduled videos work) into scripts/thumbs/.cache/captions/<id>.txt and prints
// { captions: <path>, chars }, or { captions: null, reason } when there are none
// yet (common for a fresh upload): then hook the main topic at 0:00.

const EDU_WEB = path.resolve(__dirname, "../..");
const THUMBS = path.join(EDU_WEB, "scripts", "thumbs");
const CACHE = path.join(THUMBS, ".cache");
const VIDEO_CACHE = path.join(CACHE, "videos.json");
const LEDGER = path.join(THUMBS, "ledger.json");
const SOURCES = path.join(THUMBS, "assets", "sources.json");
const BASE = "https://www.googleapis.com/youtube/v3";

let units = 0;
async function api<T>(endpoint: string, params: Record<string, string>): Promise<T> {
  const token = await getAccessToken();
  const url = new URL(`${BASE}/${endpoint}`);
  for (const [k, v] of Object.entries(params)) url.searchParams.set(k, v);
  units += 1;
  const res = await fetch(url.toString(), { headers: { Authorization: `Bearer ${token}` } });
  if (!res.ok) throw new Error(`${endpoint}.list failed: ${res.status} ${(await res.text()).slice(0, 300)}`);
  return (await res.json()) as T;
}

type VideoItem = {
  id: string;
  snippet: { title: string; description: string; publishedAt: string };
  status: { privacyStatus: UploadState["privacy"]; publishAt?: string };
};

const RECENT = 10;

async function recentVideoIds(): Promise<string[]> {
  const ch = await api<{ items?: { contentDetails: { relatedPlaylists: { uploads: string } } }[] }>("channels", {
    part: "contentDetails",
    mine: "true",
  });
  const uploads = ch.items?.[0]?.contentDetails.relatedPlaylists.uploads;
  if (!uploads) throw new Error("no uploads playlist for the OAuth channel");
  // The uploads playlist lists newest first, private and scheduled uploads included.
  const pl = await api<{ items?: { contentDetails: { videoId: string } }[] }>("playlistItems", {
    part: "contentDetails",
    playlistId: uploads,
    maxResults: String(RECENT),
  });
  const ids = (pl.items ?? []).map((i) => i.contentDetails.videoId);
  if (ids.length === 0) throw new Error("the uploads playlist is empty");
  return ids;
}

type Described = {
  videoId: string; title: string; course: string; lecture: number | null; layout: string;
  status: ThumbnailStatus; privacy: string; publishAt: string | null;
};

/** One videos.list call (1 unit) for up to 50 ids, in the given order; caches title/description. */
async function describeAll(ids: string[]): Promise<{ described: Described[]; states: UploadState[]; ledger: LedgerEntry[] }> {
  const data = await api<{ items?: VideoItem[] }>("videos", { part: "snippet,status", id: ids.join(","), maxResults: "50" });
  const byId = new Map((data.items ?? []).map((v) => [v.id, v]));
  const cache = fs.existsSync(VIDEO_CACHE) ? JSON.parse(fs.readFileSync(VIDEO_CACHE, "utf8")) : {};
  const ledger = JSON.parse(fs.readFileSync(LEDGER, "utf8")) as LedgerEntry[];
  const now = new Date();
  const out: Described[] = [];
  const states: UploadState[] = [];
  for (const id of ids) {
    const v = byId.get(id);
    if (!v) continue;
    cache[v.id] = {
      ...cache[v.id],
      title: v.snippet.title,
      description: v.snippet.description,
      privacy: v.status.privacyStatus,
      publishedAt: v.snippet.publishedAt,
    };
    const { course, lecture } = parseLectureTitle(v.snippet.title);
    const state: UploadState = { videoId: v.id, privacy: v.status.privacyStatus, publishAt: v.status.publishAt, publishedAt: v.snippet.publishedAt };
    states.push(state);
    out.push({
      videoId: v.id,
      title: v.snippet.title,
      course,
      lecture,
      layout: defaultLayout(course, lecture),
      status: thumbnailStatus(state, ledger, now),
      privacy: v.status.privacyStatus,
      publishAt: v.status.publishAt ?? null,
    });
  }
  fs.mkdirSync(CACHE, { recursive: true });
  fs.writeFileSync(VIDEO_CACHE, JSON.stringify(cache, null, 1));
  return { described: out, states, ledger };
}

async function latest(): Promise<void> {
  const { described: all, states, ledger } = await describeAll(await recentVideoIds());
  const needs = needingThumbnails(states, ledger, new Date()).map((n) => all.find((d) => d.videoId === n.videoId)!);
  // Private/unlisted with no publishAt: not scheduled, so no thumbnail (listed so the report can say so).
  const skipped = all.filter((d) => d.status === "skipped").map((d) => ({ videoId: d.videoId, title: d.title, reason: "not scheduled, skipped" }));
  console.log(JSON.stringify({ newest: all[0], needsThumbnail: needs, skipped }, null, 2));
  console.error(`checked ${all.length} recent uploads; API units used: ${units}`);
}

async function describeOne(videoId: string): Promise<void> {
  const [d] = (await describeAll([videoId])).described;
  if (!d) throw new Error(`video ${videoId} not found`);
  console.log(JSON.stringify(d, null, 2));
  console.error(`API units used: ${units}`);
}

const COOKIE_FILE = path.join(CACHE, "cookies.txt");
const dropCookies = () => fs.rmSync(COOKIE_FILE, { force: true });
// A killed run (Ctrl-C, TaskStop of a background --frame) must not leave the cookie file behind.
process.on("exit", dropCookies);
for (const sig of ["SIGINT", "SIGTERM", "SIGHUP"] as const) {
  process.once(sig, () => {
    dropCookies();
    process.exit(130);
  });
}

/** Runs `fn` with a fresh cookies.txt from .yt-profile; the file is always deleted afterwards. */
async function withCookies<T>(fn: (cookieFile: string) => T): Promise<T> {
  fs.mkdirSync(CACHE, { recursive: true });
  dropCookies(); // a stale file from an earlier killed run
  try {
    await exportCookies(COOKIE_FILE);
    return fn(COOKIE_FILE);
  } finally {
    dropCookies();
  }
}

const ytdlp = () => path.join(THUMBS, ".venv", "bin", "yt-dlp");

async function captions(videoId: string): Promise<void> {
  if (!/^[A-Za-z0-9_-]{11}$/.test(videoId)) throw new Error("bad video id");
  const none = (reason: string) => console.log(JSON.stringify({ captions: null, reason }, null, 2));
  const dir = path.join(CACHE, "captions");
  const work = path.join(dir, `${videoId}-work`);
  fs.rmSync(work, { recursive: true, force: true });
  fs.mkdirSync(work, { recursive: true });
  try {
    let run;
    try {
      run = await withCookies((cookieFile) =>
        spawnSync(ytdlp(), [
          "--cookies", cookieFile, "--skip-download", "--write-auto-sub", "--sub-lang", "en-orig,en",
          "--sub-format", "vtt", "--no-warnings", "--no-progress", "-o", path.join(work, "%(id)s.%(ext)s"),
          `https://www.youtube.com/watch?v=${videoId}`,
        ], { encoding: "utf8" }),
      );
    } catch (e) {
      return none(`could not fetch captions: ${(e as Error).message}`);
    }
    const vtts = fs.readdirSync(work).filter((f) => f.endsWith(".vtt")).sort((a, b) => Number(b.includes("en-orig")) - Number(a.includes("en-orig")));
    if (vtts.length === 0) return none(run.status === 0 ? "no captions yet" : `yt-dlp exited ${run.status}: ${(run.stderr || "").trim().split("\n").pop()}`);
    const text = vttToText(fs.readFileSync(path.join(work, vtts[0]), "utf8"));
    if (!text) return none("empty caption track");
    const out = path.join(dir, `${videoId}.txt`);
    fs.writeFileSync(out, text);
    console.log(JSON.stringify({ captions: path.relative(EDU_WEB, out), chars: text.length }, null, 2));
  } finally {
    fs.rmSync(work, { recursive: true, force: true });
  }
}

function hms(t: number): string {
  const s = Math.round(t);
  return `${Math.floor(s / 3600)}:${String(Math.floor((s % 3600) / 60)).padStart(2, "0")}:${String(s % 60).padStart(2, "0")}`;
}

async function frame(videoId: string, chapters: string[]): Promise<void> {
  const fallback = (reason: string) => console.log(JSON.stringify({ fallback: "concept", reason }, null, 2));
  let pick;
  try {
    const py = path.join(THUMBS, ".venv", "bin", "python");
    pick = await withCookies((cookieFile) =>
      spawnSync(py, [path.join(THUMBS, "picker", "pick.py"), videoId, "--cookies", cookieFile, ...chapters.flatMap((c) => ["--chapter", c])], {
        stdio: ["ignore", "inherit", "inherit"],
        cwd: EDU_WEB,
      }),
    );
  } catch (e) {
    return fallback(`could not fetch frames: ${(e as Error).message}`);
  }
  if (pick.status !== 0) return fallback(`pick.py exited ${pick.status} (download failed?)`);

  const dir = path.join(CACHE, "frames", videoId);
  const cands = JSON.parse(fs.readFileSync(path.join(dir, "candidates.json"), "utf8")) as {
    file: string; t: number; score: number; face?: [number, number, number, number];
  }[];
  const chosen = cands.find((c) => c.face && clearOfFace(HOOK_CANDIDATES, faceToCanvas(c.face)).length > 0);
  if (!chosen) return fallback(`none of ${cands.length} candidate frames leaves room for the hook beside the face`);

  const rel = freeAssetName("frames", videoId, (p) => fs.existsSync(path.join(THUMBS, "assets", p)));
  fs.copyFileSync(path.join(dir, chosen.file), path.join(THUMBS, "assets", rel));
  const sources = JSON.parse(fs.readFileSync(SOURCES, "utf8")) as Record<string, unknown>;
  sources[rel] = {
    source: `https://www.youtube.com/watch?v=${videoId}&t=${Math.round(chosen.t)}s`,
    licence: "own",
    credit: `Donald Timpson, lecture frame at ${hms(chosen.t)} (Timpson Lyceum)`,
  };
  const sorted = Object.fromEntries(Object.keys(sources).sort().map((k) => [k, sources[k]]));
  fs.writeFileSync(SOURCES, JSON.stringify(sorted, null, 2) + "\n");
  console.log(JSON.stringify({ frame: `scripts/thumbs/assets/${rel}`, face: chosen.face, t: chosen.t, candidate: chosen.file }, null, 2));
}

function arg(name: string): string | undefined {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
}

async function main(): Promise<void> {
  const frameId = arg("--frame");
  const capId = arg("--captions");
  if (capId) return captions(capId);
  if (frameId) {
    const chapters = process.argv.flatMap((a, i) => (a === "--chapter" ? [process.argv[i + 1]] : []));
    return frame(frameId, chapters);
  }
  if (process.argv.includes("--latest")) return latest();
  const id = arg("--video");
  if (id) return describeOne(id);
  throw new Error("usage: new-upload.ts --latest | --video <id> | --captions <id> | --frame <id> [--chapter m:ss ...]");
}

main().catch((e) => {
  console.error((e as Error).message);
  process.exit(1);
});
