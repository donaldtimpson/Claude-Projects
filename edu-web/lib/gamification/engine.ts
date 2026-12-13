// Real-data gamification engine. Computes each scholar's standing + achievements
// from the activity already stored (VideoProgress, QuizAttempt, course structure,
// account age) and merges in the static house scholars as pace-setters.
//
// All read-only and additive — nothing here writes. Awarding/persistence (writing
// to UserAchievement) lives in actions.ts.

import { db } from "@/lib/db";
import { cachedRead } from "@/lib/cache";
import {
  BADGE_CATALOG,
  TIERS,
  SCORING,
  sumBadgePoints,
  badgesForScholar,
  MOCK_SCHOLARS,
  type Badge,
  type Scholar,
} from "@/lib/gamification/mock";

export type RankedScholar = Scholar & { userId?: string };

// Anyone who joined before this counts as a Founding Scholar (the Lyceum's first year).
const FOUNDING_CUTOFF = new Date("2027-06-01T00:00:00Z");
const PASS_RATIO = 0.7; // a course's playlist test must be ≥70% to count as "passed"

// ---- Deterministic fallback handle (until a student picks their own) --------

const HANDLE_ADJECTIVES = [
  "Quiet", "Curious", "Wandering", "Diligent", "Restless", "Humble",
  "Bold", "Patient", "Keen", "Eager", "Steady", "Bright",
];
const HANDLE_NOUNS = [
  "Peripatetic", "Stoic", "Geometer", "Scribe", "Aspirant", "Logician",
  "Empiricist", "Dialectician", "Naturalist", "Cartographer", "Disciple", "Pupil",
];

function hash(s: string): number {
  let h = 5381;
  for (let i = 0; i < s.length; i++) h = ((h << 5) + h + s.charCodeAt(i)) >>> 0;
  return h;
}

export function generateHandle(userId: string): string {
  const h = hash(userId);
  const adj = HANDLE_ADJECTIVES[h % HANDLE_ADJECTIVES.length];
  // Unsigned shift — a signed `>>` can go negative and produce an undefined index.
  const noun = HANDLE_NOUNS[(h >>> 8) % HANDLE_NOUNS.length];
  return `${adj}${noun}`;
}

// ---- Global course structure (same for every scholar; fetched once) ---------

type Structure = {
  courses: { id: string; videoIds: string[]; categoryIds: string[]; isCurrent: boolean }[];
  allVideoIds: string[];
  videosWithQuiz: Set<string>;
  coursesWithTest: Set<string>;
  totalCategories: number;
  categoryCourses: Map<string, string[]>;
  // A course flagged `isCurrent` is still being released, so it can't be
  // "finished" yet — these sets let the completion/omniscient rules exclude it.
  currentCourseIds: Set<string>;
  currentVideoIds: Set<string>;
};

async function fetchStructure(): Promise<Structure> {
  const [courses, quizQs, totalCategories] = await Promise.all([
    db.course.findMany({
      select: {
        id: true,
        isCurrent: true,
        videos: { select: { id: true } },
        categories: { select: { categoryId: true } },
      },
    }),
    db.quizQuestion.findMany({ where: { isDraft: false }, select: { videoId: true, courseId: true } }),
    db.category.count(),
  ]);

  const videosWithQuiz = new Set<string>();
  const coursesWithTest = new Set<string>();
  for (const q of quizQs) {
    if (q.videoId) videosWithQuiz.add(q.videoId);
    if (q.courseId) coursesWithTest.add(q.courseId);
  }

  const categoryCourses = new Map<string, string[]>();
  const courseInfo = courses.map((c) => {
    const categoryIds = c.categories.map((cc) => cc.categoryId);
    for (const cat of categoryIds) {
      categoryCourses.set(cat, [...(categoryCourses.get(cat) ?? []), c.id]);
    }
    return { id: c.id, videoIds: c.videos.map((v) => v.id), categoryIds, isCurrent: c.isCurrent };
  });

  const currentCourseIds = new Set(courseInfo.filter((c) => c.isCurrent).map((c) => c.id));
  const currentVideoIds = new Set(courseInfo.filter((c) => c.isCurrent).flatMap((c) => c.videoIds));

  return {
    courses: courseInfo,
    allVideoIds: courseInfo.flatMap((c) => c.videoIds),
    videosWithQuiz,
    coursesWithTest,
    totalCategories,
    categoryCourses,
    currentCourseIds,
    currentVideoIds,
  };
}

// ---- Per-user activity ------------------------------------------------------

type ProgressRow = { videoId: string; watchedAt: Date };
type AttemptRow = { videoId: string | null; courseId: string | null; score: number; totalQuestions: number; completedAt: Date };

function longestDayStreak(dates: Date[]): number {
  if (dates.length === 0) return 0;
  const days = [...new Set(dates.map((d) => Math.floor(d.getTime() / 86_400_000)))].sort((a, b) => a - b);
  let best = 1;
  let run = 1;
  for (let i = 1; i < days.length; i++) {
    run = days[i] === days[i - 1] + 1 ? run + 1 : 1;
    best = Math.max(best, run);
  }
  return best;
}

function longestWeekRun(dates: Date[]): number {
  if (dates.length === 0) return 0;
  const weeks = [...new Set(dates.map((d) => Math.floor(d.getTime() / (7 * 86_400_000))))].sort((a, b) => a - b);
  let best = 1;
  let run = 1;
  for (let i = 1; i < weeks.length; i++) {
    run = weeks[i] === weeks[i - 1] + 1 ? run + 1 : 1;
    best = Math.max(best, run);
  }
  return best;
}

// Current (today-anchored) streak: consecutive UTC days of activity up to today.
// If there's been no activity yet today, we anchor on yesterday (grace) so the
// streak still shows — `activeToday` tells callers whether today is already kept.
export function currentDayStreak(dates: Date[]): { count: number; activeToday: boolean } {
  if (dates.length === 0) return { count: 0, activeToday: false };
  const days = new Set(dates.map((d) => Math.floor(d.getTime() / 86_400_000)));
  const today = Math.floor(Date.now() / 86_400_000);
  const activeToday = days.has(today);
  let cursor = activeToday ? today : today - 1;
  let count = 0;
  while (days.has(cursor)) {
    count++;
    cursor--;
  }
  return { count, activeToday };
}

// Evaluate one scholar from their activity. Returns the points breakdown,
// the unlocked badge keys, and the full Badge[] (catalog with unlocked flags).
function evaluate(
  progress: ProgressRow[],
  attempts: AttemptRow[],
  grantedKeys: Set<string>,
  createdAt: Date,
  structure: Structure,
  reviewStamps: Date[] = [],
  drillStamps: Date[] = [],
): { breakdown: { lectures: number; quizPts: number; completions: number; badgePts: number }; badges: Badge[]; unlocked: Set<string> } {
  const watched = new Set(progress.map((p) => p.videoId));
  const lecturesWatched = watched.size;

  // Best-of per quiz / test (no cheat pressure), plus perfect tracking.
  const bestVideo = new Map<string, { score: number; total: number }>();
  const bestCourse = new Map<string, { score: number; total: number }>();
  const perfectVideos = new Set<string>();
  const perfectCourses = new Set<string>();
  let anyPerfect = false;
  let perfectTest = false;

  for (const a of attempts) {
    const perfect = a.totalQuestions > 0 && a.score === a.totalQuestions;
    if (perfect) anyPerfect = true;
    if (a.videoId) {
      const prevV = bestVideo.get(a.videoId);
      if (!prevV || a.score > prevV.score) bestVideo.set(a.videoId, { score: a.score, total: a.totalQuestions });
      if (perfect) perfectVideos.add(a.videoId);
    }
    if (a.courseId) {
      const prev = bestCourse.get(a.courseId);
      if (!prev || a.score > prev.score) bestCourse.set(a.courseId, { score: a.score, total: a.totalQuestions });
      if (perfect) {
        perfectTest = true;
        perfectCourses.add(a.courseId);
      }
    }
  }

  // Longest run of consecutive perfect attempts (attempts arrive completedAt-asc).
  let perfectRun = 0;
  let bestPerfectRun = 0;
  for (const a of attempts) {
    if (a.totalQuestions > 0 && a.score === a.totalQuestions) {
      perfectRun += 1;
      bestPerfectRun = Math.max(bestPerfectRun, perfectRun);
    } else {
      perfectRun = 0;
    }
  }

  const videoCorrect = [...bestVideo.values()].reduce((s, v) => s + v.score, 0);
  const testCorrect = [...bestCourse.values()].reduce((s, v) => s + v.score, 0);

  // Completion + breadth.
  const completedCourses = new Set<string>();
  let halfCourse = false;
  let courseAllPerfect = false;
  let courseThreeAces = false;
  const subjects = new Set<string>();

  for (const c of structure.courses) {
    if (c.videoIds.length === 0) continue;
    const watchedCount = c.videoIds.filter((v) => watched.has(v)).length;
    if (watchedCount > 0) for (const cat of c.categoryIds) subjects.add(cat);
    if (watchedCount >= Math.ceil(c.videoIds.length / 2)) halfCourse = true;

    const allWatched = watchedCount === c.videoIds.length;
    const hasTest = structure.coursesWithTest.has(c.id);
    const best = bestCourse.get(c.id);
    const testPassed = !hasTest || (!!best && best.total > 0 && best.score / best.total >= PASS_RATIO);

    // A course still being released can't be "finished" — exclude it from every
    // completion-style achievement (but keep counting its lectures/aces/breadth).
    const inProgress = c.isCurrent;

    // Completion requires PASSING every quiz too — not just clicking "watched".
    const quizVideos = c.videoIds.filter((v) => structure.videosWithQuiz.has(v));
    const quizzesPassed = quizVideos.every((v) => {
      const b = bestVideo.get(v);
      return !!b && b.total > 0 && b.score / b.total >= PASS_RATIO;
    });
    if (!inProgress && allWatched && quizzesPassed && testPassed) completedCourses.add(c.id);

    // Aces within the course (perfect best attempt on a video quiz).
    const perfectInCourse = quizVideos.filter((v) => perfectVideos.has(v)).length;
    if (perfectInCourse >= 3) courseThreeAces = true;

    // Perfect on every quiz (and test, if any) in the course.
    if (
      !inProgress &&
      quizVideos.length > 0 &&
      quizVideos.every((v) => perfectVideos.has(v)) &&
      (!hasTest || perfectCourses.has(c.id))
    ) {
      courseAllPerfect = true;
    }
  }

  const subjectComplete = [...structure.categoryCourses.values()].some(
    (courseIds) => courseIds.length > 0 && courseIds.every((id) => completedCourses.has(id)),
  );

  // Streaks + time-of-day. Daily-review AND drill activity count toward streaks too,
  // matching getStreak() / the visible 🔥 streak — otherwise a day kept alive only by a
  // drill counts for the header but not the streak badges (the "Unwavering" gap).
  const stamps = [
    ...progress.map((p) => p.watchedAt),
    ...attempts.map((a) => a.completedAt),
    ...reviewStamps,
    ...drillStamps,
  ];
  const dayStreak = longestDayStreak(stamps);
  const weekRun = longestWeekRun(stamps);
  const hours = stamps.map((d) => d.getUTCHours());
  const nightOwl = hours.some((h) => h >= 0 && h < 5);
  const earlyBird = hours.some((h) => h >= 5 && h < 7);

  const quizzesCompleted = bestVideo.size;

  // Omniscient: everything in every FINISHED course watched, with every quiz +
  // test perfect. In-progress courses are excluded — they're not done yet, so
  // their (incomplete) content can't be required for, nor prematurely grant, it.
  const omniVideos = structure.allVideoIds.filter((v) => !structure.currentVideoIds.has(v));
  const omniscient =
    omniVideos.length > 0 &&
    omniVideos.every((v) => watched.has(v)) &&
    [...structure.videosWithQuiz].filter((v) => !structure.currentVideoIds.has(v)).every((v) => perfectVideos.has(v)) &&
    [...structure.coursesWithTest].filter((c) => !structure.currentCourseIds.has(c)).every((c) => perfectCourses.has(c));

  const rules: Record<string, boolean> = {
    "first-lecture": lecturesWatched >= 1,
    "first-quiz": quizzesCompleted >= 1,
    "lectures-25": lecturesWatched >= 25,
    "quizzes-25": quizzesCompleted >= 25,
    "lectures-100": lecturesWatched >= 100,
    "lectures-250": lecturesWatched >= 250,
    "first-perfect": anyPerfect,
    "course-3-aces": courseThreeAces,
    "perfect-streak-5": bestPerfectRun >= 5,
    "perfect-test": perfectTest,
    "course-all-perfect": courseAllPerfect,
    "half-course": halfCourse,
    "first-course": completedCourses.size >= 1,
    "three-courses": completedCourses.size >= 3,
    "subject-complete": subjectComplete,
    "streak-2": dayStreak >= 2,
    "streak-7": dayStreak >= 7,
    "weekly-month": weekRun >= 4,
    "streak-30": dayStreak >= 30,
    "streak-100": dayStreak >= 100,
    "subjects-2": subjects.size >= 2,
    "subjects-3": subjects.size >= 3,
    "subjects-5": subjects.size >= 5,
    "subjects-all": structure.totalCategories > 0 && subjects.size >= structure.totalCategories,
    "night-owl": nightOwl,
    "early-bird": earlyBird,
    // Early *participation*, not just an account: joined in the first year AND has engaged.
    "founding-scholar": createdAt < FOUNDING_CUTOFF && (lecturesWatched > 0 || attempts.length > 0),
    omniscient,
  };

  const unlocked = new Set<string>(grantedKeys);
  for (const [key, ok] of Object.entries(rules)) if (ok) unlocked.add(key);

  const badges: Badge[] = BADGE_CATALOG.map((b) => ({ ...b, unlocked: unlocked.has(b.key) }));
  const badgePts = sumBadgePoints(badges);

  return {
    breakdown: {
      lectures: lecturesWatched * SCORING.lecture,
      quizPts: videoCorrect * SCORING.quizPerCorrect + testCorrect * SCORING.testPerCorrect,
      completions: completedCourses.size * SCORING.completion,
      badgePts,
    },
    badges,
    unlocked,
  };
}

// ---- Public accessors -------------------------------------------------------

export type ScholarEntry = {
  scholar: RankedScholar;
  badges: Badge[];
  house: boolean;
  note?: string;
};

// One real user's board entry from their history.
function scholarEntry(
  u: { id: string; handle: string | null; createdAt: Date },
  progress: ProgressRow[],
  attempts: AttemptRow[],
  granted: Set<string>,
  reviewStamps: Date[],
  drillStamps: Date[],
  structure: Awaited<ReturnType<typeof fetchStructure>>,
): ScholarEntry {
  const { breakdown, badges } = evaluate(progress, attempts, granted, u.createdAt, structure, reviewStamps, drillStamps);
  return {
    scholar: {
      userId: u.id,
      handle: u.handle ?? generateHandle(u.id),
      lectures: breakdown.lectures,
      quizPts: breakdown.quizPts,
      completions: breakdown.completions,
      badgePts: breakdown.badgePts,
      standing: breakdown.lectures + breakdown.quizPts + breakdown.completions + breakdown.badgePts,
      house: false,
    },
    badges,
    house: false,
  };
}

// The viewer's own entry, computed live (a handful of per-user queries).
async function buildOne(userId: string): Promise<ScholarEntry | null> {
  const [user, progress, attempts, granted, reviews, drills, structure] = await Promise.all([
    db.user.findUnique({ where: { id: userId }, select: { id: true, handle: true, createdAt: true } }),
    db.videoProgress.findMany({ where: { userId }, select: { userId: true, videoId: true, watchedAt: true } }),
    db.quizAttempt.findMany({
      where: { userId },
      select: { userId: true, videoId: true, courseId: true, score: true, totalQuestions: true, completedAt: true },
      orderBy: { completedAt: "asc" },
    }),
    db.userAchievement.findMany({ where: { userId }, select: { key: true } }),
    db.questionReview.findMany({ where: { userId }, select: { lastReviewedAt: true } }),
    db.drillAttempt.findMany({ where: { userId }, select: { completedAt: true } }),
    fetchStructure(),
  ]);
  if (!user) return null;
  return scholarEntry(
    user,
    progress,
    attempts,
    new Set(granted.map((g) => g.key)),
    reviews.map((r) => r.lastReviewedAt),
    drills.map((d) => d.completedAt),
    structure,
  );
}

// Build every entry (real users with activity + house scholars), badges included, sorted.
async function buildAll(): Promise<ScholarEntry[]> {
  const [users, allProgress, allAttempts, allGranted, allReviews, allDrills, structure] = await Promise.all([
    db.user.findMany({ select: { id: true, handle: true, createdAt: true } }),
    db.videoProgress.findMany({ select: { userId: true, videoId: true, watchedAt: true } }),
    db.quizAttempt.findMany({
      select: { userId: true, videoId: true, courseId: true, score: true, totalQuestions: true, completedAt: true },
      orderBy: { completedAt: "asc" },
    }),
    db.userAchievement.findMany({ select: { userId: true, key: true } }),
    db.questionReview.findMany({ select: { userId: true, lastReviewedAt: true } }),
    db.drillAttempt.findMany({ select: { userId: true, completedAt: true } }),
    fetchStructure(),
  ]);

  const progressByUser = new Map<string, ProgressRow[]>();
  for (const p of allProgress) progressByUser.set(p.userId, [...(progressByUser.get(p.userId) ?? []), p]);
  const attemptsByUser = new Map<string, AttemptRow[]>();
  for (const a of allAttempts) attemptsByUser.set(a.userId, [...(attemptsByUser.get(a.userId) ?? []), a]);
  const grantedByUser = new Map<string, Set<string>>();
  for (const g of allGranted) grantedByUser.set(g.userId, (grantedByUser.get(g.userId) ?? new Set()).add(g.key));
  const reviewsByUser = new Map<string, Date[]>();
  for (const r of allReviews) reviewsByUser.set(r.userId, [...(reviewsByUser.get(r.userId) ?? []), r.lastReviewedAt]);
  const drillsByUser = new Map<string, Date[]>();
  for (const d of allDrills) drillsByUser.set(d.userId, [...(drillsByUser.get(d.userId) ?? []), d.completedAt]);

  const real: ScholarEntry[] = [];
  for (const u of users) {
    // Show everyone — even brand-new accounts with 0 standing (they sort to the bottom).
    real.push(
      scholarEntry(
        u,
        progressByUser.get(u.id) ?? [],
        attemptsByUser.get(u.id) ?? [],
        grantedByUser.get(u.id) ?? new Set<string>(),
        reviewsByUser.get(u.id) ?? [],
        drillsByUser.get(u.id) ?? [],
        structure,
      ),
    );
  }

  // House scholars (static pace-setters) keep their derived badge sets.
  const house: ScholarEntry[] = MOCK_SCHOLARS.filter((s) => s.house).map((s) => ({
    scholar: { ...s },
    badges: badgesForScholar(s),
    house: true,
    note: s.note,
  }));

  return [...real, ...house].sort((a, b) => b.scholar.standing - a.scholar.standing);
}

// The leaderboard scans every user's whole history, and it's viewed far more often
// than it changes meaningfully — a few minutes' lag is fine for everyone else.
const cachedBuildAll = cachedRead("leaderboard", buildAll, { revalidate: 5 * 60 });

// The cached board with the viewer's own row recomputed live and re-ranked: a
// student who just took a quiz (or just signed up) must see it count at once,
// not be told they're "not on the board yet" for five minutes.
async function boardFor(viewerId?: string | null): Promise<ScholarEntry[]> {
  const cached = await cachedBuildAll();
  if (!viewerId) return cached;
  const mine = await buildOne(viewerId);
  if (!mine) return cached;
  return [...cached.filter((e) => e.scholar.userId !== viewerId), mine].sort(
    (a, b) => b.scholar.standing - a.scholar.standing,
  );
}

export async function getLeaderboard(viewerId?: string | null): Promise<ScholarEntry[]> {
  return boardFor(viewerId);
}

export async function getScholarByHandle(
  handle: string,
  viewerId?: string | null,
): Promise<(ScholarEntry & { rank: number; total: number }) | null> {
  const all = await boardFor(viewerId);
  const target = handle.toLowerCase();
  const idx = all.findIndex((e) => e.scholar.handle.toLowerCase() === target);
  if (idx === -1) return null;
  return { ...all[idx], rank: idx + 1, total: all.length };
}

// Scholars who have aced a given video's quiz (a perfect best attempt), in
// earliest-ace order, shown by pseudonym on the lecture page's Hall of Aces.
export async function getQuizAces(videoId: string): Promise<{ userId: string; handle: string }[]> {
  const attempts = await db.quizAttempt.findMany({
    where: { videoId, totalQuestions: { gt: 0 } },
    select: {
      userId: true,
      score: true,
      totalQuestions: true,
      user: { select: { handle: true } },
    },
    orderBy: { completedAt: "asc" },
  });
  const acers = new Map<string, string>();
  for (const a of attempts) {
    if (a.score === a.totalQuestions && !acers.has(a.userId)) {
      acers.set(a.userId, a.user.handle ?? generateHandle(a.userId));
    }
  }
  return [...acers.entries()].map(([userId, handle]) => ({ userId, handle }));
}

// A user's full badge set (rule-earned ∪ instructor-granted) for their own
// dashboard. Read-only — no persistence.
export async function getUserBadges(userId: string): Promise<Badge[]> {
  const [structure, progress, attempts, user, granted, reviews, drills] = await Promise.all([
    fetchStructure(),
    db.videoProgress.findMany({ where: { userId }, select: { videoId: true, watchedAt: true } }),
    db.quizAttempt.findMany({
      where: { userId },
      select: { videoId: true, courseId: true, score: true, totalQuestions: true, completedAt: true },
      orderBy: { completedAt: "asc" },
    }),
    db.user.findUnique({ where: { id: userId }, select: { createdAt: true } }),
    db.userAchievement.findMany({ where: { userId }, select: { key: true } }),
    db.questionReview.findMany({ where: { userId }, select: { lastReviewedAt: true } }),
    db.drillAttempt.findMany({ where: { userId }, select: { completedAt: true } }),
  ]);
  if (!user) return BADGE_CATALOG.map((b) => ({ ...b, unlocked: false }));
  const grantedKeys = new Set(granted.map((g) => g.key));
  const reviewStamps = reviews.map((r) => r.lastReviewedAt);
  const drillStamps = drills.map((d) => d.completedAt);
  return evaluate(progress, attempts, grantedKeys, user.createdAt, structure, reviewStamps, drillStamps).badges;
}

// A user's current (today-anchored) learning streak — any activity that day
// (lecture watched, quiz taken, or review done) keeps it alive. For the
// dashboard streak stat + header badge.
export async function getStreak(userId: string): Promise<{ count: number; activeToday: boolean }> {
  const [progress, attempts, reviews, drills] = await Promise.all([
    db.videoProgress.findMany({ where: { userId }, select: { watchedAt: true } }),
    db.quizAttempt.findMany({ where: { userId }, select: { completedAt: true } }),
    db.questionReview.findMany({ where: { userId }, select: { lastReviewedAt: true } }),
    db.drillAttempt.findMany({ where: { userId }, select: { completedAt: true } }),
  ]);
  const stamps = [
    ...progress.map((p) => p.watchedAt),
    ...attempts.map((a) => a.completedAt),
    ...reviews.map((r) => r.lastReviewedAt),
    ...drills.map((d) => d.completedAt),
  ];
  return currentDayStreak(stamps);
}

// Evaluate a user's rule-based achievements, persist any newly-earned ones to
// UserAchievement, and return just the freshly-unlocked badges (for an "unlocked!"
// toast). Called from the mark-watched / save-quiz server actions. Idempotent —
// re-running awards nothing new.
export async function syncAchievements(userId: string): Promise<Badge[]> {
  const [structure, progress, attempts, user, existing, reviews, drills] = await Promise.all([
    fetchStructure(),
    db.videoProgress.findMany({ where: { userId }, select: { videoId: true, watchedAt: true } }),
    db.quizAttempt.findMany({
      where: { userId },
      select: { videoId: true, courseId: true, score: true, totalQuestions: true, completedAt: true },
      orderBy: { completedAt: "asc" },
    }),
    db.user.findUnique({ where: { id: userId }, select: { createdAt: true } }),
    db.userAchievement.findMany({ where: { userId }, select: { key: true } }),
    db.questionReview.findMany({ where: { userId }, select: { lastReviewedAt: true } }),
    db.drillAttempt.findMany({ where: { userId }, select: { completedAt: true } }),
  ]);
  if (!user) return [];

  // Rule-based only (no granted union) — grants are awarded separately by admins.
  const reviewStamps = reviews.map((r) => r.lastReviewedAt);
  const drillStamps = drills.map((d) => d.completedAt);
  const { unlocked } = evaluate(progress, attempts, new Set(), user.createdAt, structure, reviewStamps, drillStamps);
  const have = new Set(existing.map((e) => e.key));
  const fresh = [...unlocked].filter((k) => !have.has(k));
  if (fresh.length === 0) return [];

  await db.userAchievement.createMany({
    data: fresh.map((key) => ({ userId, key })),
    skipDuplicates: true,
  });

  const freshSet = new Set(fresh);
  return BADGE_CATALOG.filter((b) => freshSet.has(b.key)).map((b) => ({ ...b, unlocked: true }));
}
