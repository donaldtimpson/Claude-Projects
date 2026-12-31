// Builds the end-screen plan for scripts/yt-endscreens.ts: for every PUBLIC,
// non-Short lecture (>= 25 s) in a course, which video its end screen should
// point at. Read-only: Prisma reads + YouTube Data API list calls.
//
//  - Normal lecture  -> the next PUBLIC lecture in the course's site order
//                       (Video.position, which matches the playlist).
//  - Last lecture    -> the first public lecture of the natural next course,
//                       chosen from the CourseLink graph (edges bind to the
//                       canonical / representative offering):
//                         1. a RECOMMENDED "leads to" edge (most-viewed target wins)
//                         2. else a RELATED edge (most-viewed wins)
//                         3. else the most-viewed course in the same category,
//                            skipping courses that lead INTO this one (no going backwards)

import type { PrismaClient } from "@prisma/client";
import { getAccessToken } from "./youtube-oauth";

export const MIN_SECONDS = 25;

export type YtInfo = { id: string; privacy: string; seconds: number; views: number; title: string; description: string; channelId: string };

export const CHANNEL_ID = "UCkV7A7n4H0880ia0Z5DuDZw";

// Public videos in playlists the site does not sync (unlisted playlist, public
// videos). Treated as an extra offering of `sibling`'s subject, in playlist order.
const EXTRA_PLAYLISTS = [{ playlistId: "PLJWhXkxQzDF7sRNq3CIcgkt3rbhn32ag_", title: "Geometry (2019)", siblingOf: "Geometry (2024)" }];

async function fetchPlaylistOrder(playlistId: string): Promise<{ youtubeVideoId: string; title: string; position: number }[]> {
  const token = await getAccessToken();
  const out: { youtubeVideoId: string; title: string; position: number }[] = [];
  let pageToken = "";
  do {
    const url = new URL("https://www.googleapis.com/youtube/v3/playlistItems");
    url.searchParams.set("part", "snippet");
    url.searchParams.set("playlistId", playlistId);
    url.searchParams.set("maxResults", "50");
    if (pageToken) url.searchParams.set("pageToken", pageToken);
    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (!res.ok) throw new Error(`playlistItems.list ${res.status} ${await res.text()}`);
    const data = (await res.json()) as { items?: any[]; nextPageToken?: string };
    for (const it of data.items ?? []) out.push({ youtubeVideoId: it.snippet.resourceId.videoId, title: it.snippet.title, position: it.snippet.position });
    pageToken = data.nextPageToken ?? "";
  } while (pageToken);
  return out.sort((a, b) => a.position - b.position);
}

export type PlanItem = {
  youtubeVideoId: string;
  title: string;
  courseId: string;
  courseTitle: string;
  position: number; // 0-based index in the course's site order
  seconds: number;
  target: { youtubeVideoId: string; title: string; courseTitle: string };
  isLast: boolean;
};

export type CourseMapping = {
  fromCourse: string;
  representative: string;
  rule: "RECOMMENDED" | "RELATED" | "SAME_CATEGORY_MOST_VIEWED" | "NONE";
  toCourse: string;
  toVideo: string;
  toTitle: string;
};

export type Plan = {
  generatedAt: string;
  courseOrder: { courseId: string; title: string; views: number }[];
  items: PlanItem[];
  skipped: { youtubeVideoId: string; title: string; reason: string }[];
  mappings: CourseMapping[];
};

function isoSeconds(d: string): number {
  const m = /P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?/.exec(d) ?? [];
  return (+(m[1] ?? 0)) * 86400 + (+(m[2] ?? 0)) * 3600 + (+(m[3] ?? 0)) * 60 + (+(m[4] ?? 0));
}

// videos.list (owner token, so private/unlisted come back too). 1 quota unit / 50 ids.
export async function fetchYtInfo(ids: string[]): Promise<Map<string, YtInfo>> {
  const token = await getAccessToken();
  const out = new Map<string, YtInfo>();
  for (let i = 0; i < ids.length; i += 50) {
    const url = new URL("https://www.googleapis.com/youtube/v3/videos");
    url.searchParams.set("part", "status,contentDetails,statistics,snippet");
    url.searchParams.set("id", ids.slice(i, i + 50).join(","));
    url.searchParams.set("maxResults", "50");
    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (!res.ok) throw new Error(`videos.list ${res.status} ${await res.text()}`);
    const data = (await res.json()) as { items?: any[] };
    for (const it of data.items ?? []) {
      out.set(it.id, {
        id: it.id,
        privacy: it.status?.privacyStatus ?? "unknown",
        seconds: isoSeconds(it.contentDetails?.duration ?? ""),
        views: Number(it.statistics?.viewCount ?? 0),
        title: it.snippet?.title ?? "",
        description: it.snippet?.description ?? "",
        channelId: it.snippet?.channelId ?? "",
      });
    }
  }
  return out;
}

// Most-watched courses first: the audit's 365-day playlist ranking, then the
// rest by lifetime views summed over their videos.
const AUDIT_ORDER = [
  "University Physics I (2025)",
  "History of Philosophy (2024)",
  "General Topology (Point Set Topology)",
  "University Physics II (2026) – Electricity & Magnetism",
  "History of Rome – Titus Livius (2025)",
  "Linear Algebra (2026)",
  "Discrete Math (2025)",
];

export async function buildPlan(prisma: PrismaClient): Promise<Plan> {
  const courses = await prisma.course.findMany({
    include: {
      videos: { orderBy: { position: "asc" }, select: { youtubeVideoId: true, title: true, position: true } },
      categories: { select: { categoryId: true } },
    },
  });
  const known = new Set(courses.flatMap((c) => c.videos.map((v) => v.youtubeVideoId)));
  for (const x of EXTRA_PLAYLISTS) {
    const sib = courses.find((c) => c.title === x.siblingOf);
    if (!sib) continue;
    const vids = (await fetchPlaylistOrder(x.playlistId)).filter((v) => !known.has(v.youtubeVideoId));
    courses.push({ ...sib, id: `extra:${x.playlistId}`, title: x.title, canonicalCourseId: sib.canonicalCourseId ?? sib.id, videos: vids });
  }
  const links = await prisma.courseLink.findMany();
  const yt = await fetchYtInfo(courses.flatMap((c) => c.videos.map((v) => v.youtubeVideoId)));

  const byId = new Map(courses.map((c) => [c.id, c]));
  const rep = (id: string) => byId.get(id)?.canonicalCourseId ?? id;
  const isPublic = (vid: string) => yt.get(vid)?.privacy === "public" && yt.get(vid)?.channelId === CHANNEL_ID;
  const eligible = (vid: string) => isPublic(vid) && (yt.get(vid)?.seconds ?? 0) >= MIN_SECONDS;
  const courseViews = new Map(courses.map((c) => [c.id, c.videos.reduce((s, v) => s + (yt.get(v.youtubeVideoId)?.views ?? 0), 0)]));
  // A subject's views = all its offerings together.
  const subjectViews = (repId: string) =>
    courses.filter((c) => rep(c.id) === repId).reduce((s, c) => s + (courseViews.get(c.id) ?? 0), 0);
  const firstPublic = (courseId: string) => byId.get(courseId)!.videos.find((v) => isPublic(v.youtubeVideoId));
  const pickMostViewed = (repIds: string[]) =>
    [...new Set(repIds)].filter((id) => firstPublic(id)).sort((a, b) => subjectViews(b) - subjectViews(a))[0];

  // Courses that (transitively) lead INTO repId via RECOMMENDED edges.
  const ancestors = (repId: string) => {
    const seen = new Set<string>();
    const stack = [repId];
    while (stack.length) {
      const cur = stack.pop()!;
      for (const l of links) if (l.kind === "RECOMMENDED" && rep(l.toCourseId) === cur && !seen.has(rep(l.fromCourseId))) {
        seen.add(rep(l.fromCourseId));
        stack.push(rep(l.fromCourseId));
      }
    }
    return seen;
  };

  const nextCourse = (courseId: string): { rule: CourseMapping["rule"]; to?: string } => {
    const r = rep(courseId);
    const recs = links.filter((l) => l.kind === "RECOMMENDED" && rep(l.fromCourseId) === r).map((l) => rep(l.toCourseId)).filter((x) => x !== r);
    if (recs.length) return { rule: "RECOMMENDED", to: pickMostViewed(recs) };
    const rel = links
      .filter((l) => l.kind === "RELATED" && (rep(l.fromCourseId) === r || rep(l.toCourseId) === r))
      .map((l) => (rep(l.fromCourseId) === r ? rep(l.toCourseId) : rep(l.fromCourseId)))
      .filter((x) => x !== r);
    if (rel.length) return { rule: "RELATED", to: pickMostViewed(rel) };
    const cats = new Set(byId.get(r)!.categories.map((c) => c.categoryId));
    const anc = ancestors(r);
    const same = courses
      .filter((c) => rep(c.id) === c.id && c.id !== r && !anc.has(c.id) && c.categories.some((x) => cats.has(x.categoryId)))
      .map((c) => c.id);
    if (same.length) return { rule: "SAME_CATEGORY_MOST_VIEWED", to: pickMostViewed(same) };
    return { rule: "NONE" };
  };

  const rank = (c: (typeof courses)[number]) => {
    const i = AUDIT_ORDER.indexOf(c.title);
    return i === -1 ? AUDIT_ORDER.length : i;
  };
  const ordered = [...courses].sort((a, b) => rank(a) - rank(b) || (courseViews.get(b.id)! - courseViews.get(a.id)!));

  const items: PlanItem[] = [];
  const skipped: Plan["skipped"] = [];
  const mappings: CourseMapping[] = [];
  for (const c of ordered) {
    const vids = c.videos;
    const pubIdx = vids.map((v, i) => (isPublic(v.youtubeVideoId) ? i : -1)).filter((i) => i >= 0);
    const nc = nextCourse(c.id);
    const ncFirst = nc.to ? firstPublic(nc.to) : undefined;
    mappings.push({
      fromCourse: c.title,
      representative: byId.get(rep(c.id))!.title,
      rule: ncFirst ? nc.rule : "NONE",
      toCourse: nc.to ? byId.get(nc.to)!.title : "",
      toVideo: ncFirst?.youtubeVideoId ?? "",
      toTitle: ncFirst?.title ?? "",
    });
    vids.forEach((v, i) => {
      const info = yt.get(v.youtubeVideoId);
      if (!info) return skipped.push({ youtubeVideoId: v.youtubeVideoId, title: v.title, reason: "not returned by API (deleted?)" });
      if (info.channelId !== CHANNEL_ID) return skipped.push({ youtubeVideoId: v.youtubeVideoId, title: v.title, reason: "not our channel" });
      if (info.privacy !== "public") return skipped.push({ youtubeVideoId: v.youtubeVideoId, title: v.title, reason: info.privacy });
      if (!eligible(v.youtubeVideoId)) return skipped.push({ youtubeVideoId: v.youtubeVideoId, title: v.title, reason: `too short (${info.seconds}s)` });
      const nextI = pubIdx.find((j) => j > i);
      let target: PlanItem["target"] | undefined;
      if (nextI !== undefined) target = { youtubeVideoId: vids[nextI].youtubeVideoId, title: vids[nextI].title, courseTitle: c.title };
      else if (ncFirst) target = { youtubeVideoId: ncFirst.youtubeVideoId, title: ncFirst.title, courseTitle: byId.get(nc.to!)!.title };
      if (!target) return skipped.push({ youtubeVideoId: v.youtubeVideoId, title: v.title, reason: "no target video" });
      items.push({
        youtubeVideoId: v.youtubeVideoId, title: v.title, courseId: c.id, courseTitle: c.title,
        position: i, seconds: info.seconds, target, isLast: nextI === undefined,
      });
    });
  }
  return {
    generatedAt: new Date().toISOString(),
    courseOrder: ordered.map((c) => ({ courseId: c.id, title: c.title, views: courseViews.get(c.id)! })),
    items, skipped, mappings,
  };
}
