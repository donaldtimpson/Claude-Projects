import { revalidateTag, unstable_cache } from "next/cache";

// Shared cache for public catalog reads (courses, lectures, notes, problem sets,
// announcements…). The Neon free plan bills for every minute the database is
// awake, and it only sleeps after 5 idle minutes — so public pages that query on
// every visit (students, crawlers) keep it up all day. Cached reads are served
// from Vercel's data cache instead and never wake the database.
//
// Freshness: any in-app write to a catalog model busts the tag immediately (see
// the Prisma extension in lib/db.ts). Writes made outside the app (CLI import
// scripts) appear within CATALOG_REVALIDATE_SECONDS.
export const CATALOG_TAG = "catalog";
export const CATALOG_REVALIDATE_SECONDS = 60 * 60;

// Models whose writes change what the cached pages show. Most per-user activity
// (progress, reviews, drills, sessions…) is deliberately absent: it's frequent and
// never read through the cache. QuizAttempt is the exception — a lecture page
// lists who has aced its quiz.
export const CATALOG_MODELS = new Set([
  "Course",
  "CourseLink",
  "Category",
  "CourseCategory",
  "Video",
  "LectureNote",
  "QuizQuestion",
  "Section",
  "ProblemSet",
  "ProblemSetVideo",
  "VideoLesson",
  "Resource",
  "CourseResource",
  "Announcement",
  "Comment",
  "QuizAttempt",
]);

// The data cache stores JSON, which would turn Dates into strings. Tag them on the
// way in and revive them on the way out so callers get the same shapes Prisma returns.
const DATE_KEY = "__date";

function encode(value: unknown): unknown {
  if (value instanceof Date) return { [DATE_KEY]: value.toISOString() };
  if (Array.isArray(value)) return value.map(encode);
  if (value && typeof value === "object") {
    return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, encode(v)]));
  }
  return value;
}

function decode(value: unknown): unknown {
  if (Array.isArray(value)) return value.map(decode);
  if (value && typeof value === "object") {
    const obj = value as Record<string, unknown>;
    const keys = Object.keys(obj);
    if (keys.length === 1 && keys[0] === DATE_KEY) return new Date(obj[DATE_KEY] as string);
    return Object.fromEntries(keys.map((k) => [k, decode(obj[k])]));
  }
  return value;
}

// A cached entry outlives the code that wrote it, so key on the deployment: a
// deploy that changes a loader's shape never reads entries from the old one.
const DEPLOYMENT = process.env.VERCEL_DEPLOYMENT_ID ?? process.env.VERCEL_GIT_COMMIT_SHA ?? "local";

/**
 * Wrap a read so repeat calls (same args) are served from the data cache. Tagged
 * `catalog` reads expire on any catalog write; untagged ones only on the timer.
 */
export function cachedRead<A extends unknown[], R>(
  key: string,
  fn: (...args: A) => Promise<R>,
  { revalidate, tags = [] }: { revalidate: number; tags?: string[] },
): (...args: A) => Promise<R> {
  const cached = unstable_cache(async (...args: A) => encode(await fn(...args)), [DEPLOYMENT, key], {
    tags,
    revalidate,
  });
  return async (...args: A) => decode(await cached(...args)) as R;
}

/** A cached public catalog read: fresh after any catalog write, else hourly. */
export function cachedCatalog<A extends unknown[], R>(
  key: string,
  fn: (...args: A) => Promise<R>,
): (...args: A) => Promise<R> {
  return cachedRead(key, fn, { revalidate: CATALOG_REVALIDATE_SECONDS, tags: [CATALOG_TAG] });
}

/** Expire every cached catalog read. Safe to call outside a request (no-op there). */
export function bustCatalog() {
  try {
    revalidateTag(CATALOG_TAG, { expire: 0 });
  } catch {
    // Outside a Next request (scripts, tests) there's no cache to bust.
  }
}
