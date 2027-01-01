import "dotenv/config";
import fs from "node:fs";
import path from "node:path";
import { getAccessToken } from "../../lib/youtube-oauth";

// Caches title / description / privacy for thumbnail specs, in the shape
// render.ts and check-specs.ts read: scripts/thumbs/.cache/videos.json =
// { [videoId]: { title, description, privacy, publishedAt, playlistId? } }.
//
// Quota-frugal by design (the Data API quota is shared): videos.list is batched
// 50 ids per call (1 unit each), playlistItems.list is 1 unit per page of 50,
// playlists.list is 1 unit per page. Never calls search.list. Uses the OAuth
// token so private / scheduled uploads are visible too. Tokens are never printed.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/fetch-videos.ts --videos id1,id2 --playlists PL...,PL...
//   npx tsx scripts/thumbs/fetch-videos.ts --find-playlists "Linear Algebra (2026)"
//   add --refresh to re-fetch ids that are already cached

const BASE = "https://www.googleapis.com/youtube/v3";
const CACHE_FILE = path.resolve(__dirname, ".cache", "videos.json");

export type CachedVideo = {
  title: string;
  description: string;
  privacy: string;
  publishedAt: string;
  playlistId?: string;
};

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

type Page<I> = { items?: I[]; nextPageToken?: string };

async function playlistVideoIds(playlistId: string): Promise<string[]> {
  const ids: string[] = [];
  let pageToken: string | undefined;
  do {
    const data = await api<Page<{ contentDetails: { videoId: string } }>>("playlistItems", {
      part: "contentDetails",
      playlistId,
      maxResults: "50",
      ...(pageToken ? { pageToken } : {}),
    });
    for (const it of data.items ?? []) ids.push(it.contentDetails.videoId);
    pageToken = data.nextPageToken;
  } while (pageToken);
  return ids;
}

async function findPlaylists(needles: string[]): Promise<void> {
  let pageToken: string | undefined;
  do {
    const data = await api<Page<{ id: string; snippet: { title: string }; contentDetails: { itemCount: number } }>>(
      "playlists",
      { part: "snippet,contentDetails", mine: "true", maxResults: "50", ...(pageToken ? { pageToken } : {}) },
    );
    for (const p of data.items ?? []) {
      const t = p.snippet.title.toLowerCase();
      if (needles.some((n) => t.includes(n.toLowerCase()))) {
        console.log(`${p.id}\t${p.contentDetails.itemCount} items\t${p.snippet.title}`);
      }
    }
    pageToken = data.nextPageToken;
  } while (pageToken);
}

type VideoItem = {
  id: string;
  snippet: { title: string; description: string; publishedAt: string };
  status: { privacyStatus: string };
};

async function fetchVideos(ids: string[]): Promise<Record<string, Omit<CachedVideo, "playlistId">>> {
  const out: Record<string, Omit<CachedVideo, "playlistId">> = {};
  for (let i = 0; i < ids.length; i += 50) {
    const data = await api<Page<VideoItem>>("videos", { part: "snippet,status", id: ids.slice(i, i + 50).join(","), maxResults: "50" });
    for (const v of data.items ?? []) {
      out[v.id] = {
        title: v.snippet.title,
        description: v.snippet.description,
        privacy: v.status.privacyStatus,
        publishedAt: v.snippet.publishedAt,
      };
    }
  }
  return out;
}

function arg(name: string): string | undefined {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
}
const list = (s: string | undefined) => (s ? s.split(",").map((x) => x.trim()).filter(Boolean) : []);

async function main(): Promise<void> {
  const find = arg("--find-playlists");
  if (find) {
    await findPlaylists(find.split("|"));
    console.log(`API units used: ${units}`);
    return;
  }
  const videoIds = list(arg("--videos"));
  const playlistIds = list(arg("--playlists"));
  if (!videoIds.length && !playlistIds.length) {
    throw new Error('usage: fetch-videos.ts [--videos id,...] [--playlists PL...,...] [--refresh] | --find-playlists "a|b"');
  }
  const cache: Record<string, CachedVideo> = fs.existsSync(CACHE_FILE) ? JSON.parse(fs.readFileSync(CACHE_FILE, "utf8")) : {};
  const refresh = process.argv.includes("--refresh");

  const playlistOf: Record<string, string> = {};
  for (const pl of playlistIds) for (const id of await playlistVideoIds(pl)) playlistOf[id] = pl;

  const wanted = [...new Set([...videoIds, ...Object.keys(playlistOf)])];
  const toFetch = refresh ? wanted : wanted.filter((id) => !cache[id]);
  const fetched = await fetchVideos(toFetch);
  for (const id of wanted) {
    const v = fetched[id] ?? cache[id];
    if (!v) {
      console.warn(`not found (deleted or not visible): ${id}`);
      continue;
    }
    cache[id] = { ...v, ...(playlistOf[id] ? { playlistId: playlistOf[id] } : cache[id]?.playlistId ? { playlistId: cache[id].playlistId } : {}) };
  }
  fs.mkdirSync(path.dirname(CACHE_FILE), { recursive: true });
  fs.writeFileSync(CACHE_FILE, JSON.stringify(cache, null, 1));
  console.log(`${wanted.length} videos (${toFetch.length} fetched, ${wanted.length - toFetch.length} from cache) -> ${path.relative(process.cwd(), CACHE_FILE)}`);
  console.log(`API units used: ${units}`);
}

if (require.main === module) {
  main().catch((e) => {
    console.error((e as Error).message);
    process.exit(1);
  });
}
