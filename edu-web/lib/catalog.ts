import { db } from "./db";
import { cachedCatalog } from "./cache";
import { getQuizAces } from "./gamification/engine";

// Cached public reads behind the site's browse pages (see lib/cache.ts). Each
// loader gathers everything a page shows to a signed-out visitor; per-viewer data
// (progress, enrollment, blocks) stays live in the page itself.

export const getHomeCatalog = cachedCatalog("home", async () => {
  const [courses, categories, currentCourses, announcements] = await Promise.all([
    db.course.findMany({
      // Only representative (canonical) offerings in the browse grid; other
      // offerings are reachable from a course's page.
      where: { canonicalCourseId: null },
      orderBy: [{ publishedAt: "desc" }, { createdAt: "desc" }],
      include: { _count: { select: { videos: true } } },
    }),
    db.category.findMany({
      orderBy: { name: "asc" },
      // Count only canonical offerings, matching the category page's list.
      include: { _count: { select: { courses: { where: { course: { canonicalCourseId: null } } } } } },
    }),
    db.course.findMany({
      where: { isCurrent: true },
      orderBy: { publishedAt: "desc" },
      include: {
        videos: {
          orderBy: [{ publishedAt: "desc" }, { position: "desc" }],
          take: 1,
        },
      },
    }),
    db.announcement.findMany({
      where: { courseId: null },
      orderBy: [{ pinned: "desc" }, { createdAt: "desc" }],
      include: { course: { select: { id: true, title: true } } },
    }),
  ]);
  return { courses, categories, currentCourses, announcements };
});

export const getCourseMeta = cachedCatalog("course-meta", (courseId: string) =>
  db.course.findUnique({
    where: { id: courseId },
    select: {
      title: true,
      description: true,
      thumbnailUrl: true,
      videos: { select: { thumbnailUrl: true }, orderBy: { position: "asc" }, take: 1 },
    },
  }),
);

export const getCoursePage = cachedCatalog("course", async (courseId: string) => {
  const course = await db.course.findUnique({
    where: { id: courseId },
    include: {
      videos: {
        // Chronological (oldest lecture first). publishedAt is reliable lecture
        // order across all courses; position can be reversed for active playlists
        // that YouTube sorts newest-first.
        orderBy: [{ publishedAt: "asc" }, { position: "asc" }],
        include: { _count: { select: { comments: true } } },
      },
      _count: { select: { quizQuestions: { where: { isDraft: false } } } },
      resources: {
        include: { resource: true },
        orderBy: [{ position: "asc" }, { resource: { kind: "asc" } }],
      },
    },
  });
  if (!course) return null;

  // Connections live on the subject's canonical (representative) course; a sibling
  // offering inherits them.
  const repId = course.canonicalCourseId ?? course.id;

  const [announcements, reviewQuestionCount, sectionCount, problemSets, connectionLinks, otherOfferings] =
    await Promise.all([
      db.announcement.findMany({
        where: { OR: [{ courseId }, { courseId: null }] },
        orderBy: [{ pinned: "desc" }, { createdAt: "desc" }],
        include: { course: { select: { id: true, title: true } } },
      }),
      // Course Review drills the whole pool — per-lecture quizzes AND the course test.
      db.quizQuestion.count({
        where: { isDraft: false, OR: [{ courseId, videoId: null }, { video: { courseId } }] },
      }),
      db.section.count({ where: { courseId: course.id } }),
      // Public problem sets for this course (published only; drafts are admin-only).
      db.problemSet.findMany({
        where: { courseId: course.id, isDraft: false },
        orderBy: { createdAt: "asc" },
        select: {
          id: true,
          title: true,
          points: true,
          solution: true,
          solutionsPublic: true,
          videos: { select: { video: { select: { id: true, title: true } } } },
        },
      }),
      db.courseLink.findMany({
        where: { OR: [{ fromCourseId: repId }, { toCourseId: repId }] },
        include: {
          fromCourse: { select: { id: true, title: true } },
          toCourse: { select: { id: true, title: true } },
        },
      }),
      // Other offerings of this subject (representative + siblings, minus this one).
      db.course.findMany({
        where: { OR: [{ id: repId }, { canonicalCourseId: repId }], NOT: { id: course.id } },
        orderBy: { publishedAt: "desc" },
        select: { id: true, title: true, publishedAt: true },
      }),
    ]);

  return {
    course,
    repId,
    announcements,
    reviewQuestionCount,
    sectionCount,
    problemSets,
    connectionLinks,
    otherOfferings,
  };
});

export const getLectureMeta = cachedCatalog("lecture-meta", (videoId: string) =>
  db.video.findUnique({
    where: { id: videoId },
    select: {
      courseId: true,
      title: true,
      description: true,
      thumbnailUrl: true,
      course: { select: { title: true } },
    },
  }),
);

export const getLecturePage = cachedCatalog("lecture", async (videoId: string) => {
  const video = await db.video.findUnique({ where: { id: videoId }, include: { course: true } });
  if (!video) return null;
  const courseId = video.courseId;

  const [questions, siblings, comments, note, problemSetLinks, lessonLinks, testQuestionCount] =
    await Promise.all([
      db.quizQuestion.findMany({ where: { videoId, isDraft: false }, orderBy: { position: "asc" } }),
      db.video.findMany({
        where: { courseId },
        // Chronological order so prev/next nav follows lecture order (see course page note).
        orderBy: [{ publishedAt: "asc" }, { position: "asc" }],
        select: { id: true, title: true, position: true },
      }),
      // Every comment; the page filters out authors the viewer has blocked.
      db.comment.findMany({
        where: { videoId },
        include: { user: { select: { id: true, name: true } } },
        orderBy: { createdAt: "asc" },
      }),
      db.lectureNote.findUnique({ where: { videoId } }),
      // Problem sets tagged as covering this lecture.
      db.problemSetVideo.findMany({
        where: { videoId, problemSet: { isDraft: false } },
        include: { problemSet: { select: { id: true, title: true, points: true } } },
      }),
      db.videoLesson.findMany({ where: { videoId }, select: { lessonSlug: true } }),
      db.quizQuestion.count({ where: { courseId, videoId: null, isDraft: false } }),
    ]);

  const aces = questions.length > 0 ? await getQuizAces(videoId) : [];

  return {
    video,
    questions,
    siblings,
    comments,
    note,
    problemSets: problemSetLinks.map((link) => link.problemSet),
    lessonSlugs: lessonLinks.map((l) => l.lessonSlug),
    testQuestionCount,
    aces,
  };
});

export const getCategoryPage = cachedCatalog("category", (slug: string) =>
  db.category.findUnique({
    where: { slug },
    include: {
      courses: {
        include: {
          course: {
            include: { _count: { select: { videos: true } } },
          },
        },
      },
    },
  }),
);

export const getCourseMapData = cachedCatalog("course-map", async () => {
  const [courses, links] = await Promise.all([
    db.course.findMany({ select: { id: true, title: true, shortTitle: true } }),
    db.courseLink.findMany({ select: { fromCourseId: true, toCourseId: true, kind: true } }),
  ]);
  return { courses, links };
});

// Public problem-set page: the set, its course's lecture order (for the Covers
// chips), and published siblings for prev/next. The viewer's own homework stays live.
export const getProblemSetPage = cachedCatalog("problem-set", async (problemSetId: string) => {
  const ps = await db.problemSet.findUnique({
    where: { id: problemSetId },
    include: {
      course: { select: { id: true, title: true, manualOrder: true } },
      videos: {
        include: { video: { select: { id: true, title: true, position: true } } },
      },
    },
  });
  if (!ps) return null;
  const [courseVideos, siblings] = await Promise.all([
    db.video.findMany({
      where: { courseId: ps.courseId },
      select: { id: true, position: true, publishedAt: true },
    }),
    db.problemSet.findMany({
      where: { courseId: ps.courseId, isDraft: false },
      orderBy: { createdAt: "asc" },
      select: { id: true, title: true },
    }),
  ]);
  return { ps, courseVideos, siblings };
});

// Printable lecture notes (drafts included; the page decides who may see one).
export const getPrintNote = cachedCatalog("print-note", (videoId: string) =>
  db.video.findUnique({
    where: { id: videoId },
    select: {
      title: true,
      courseId: true,
      course: { select: { title: true } },
      lectureNote: { select: { content: true, isDraft: true } },
    },
  }),
);
