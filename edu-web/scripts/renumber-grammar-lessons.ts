import { PrismaClient } from "@prisma/client";

// One-off (Dec 2026): the Grammar course went from 19 to 20 lessons. Lesson 12 split into
// Pronouns in Depth (lesson-12) and Adjectives in Depth (new lesson-13), and the old
// lesson-13 … lesson-19 became lesson-14 … lesson-20. Lesson slugs are plain strings in the
// database (no FK), so stored rows written under the OLD numbering must shift up by one:
//
//   DrillAttempt.slug       lesson-13…19 → lesson-14…20   (only rows completed before --cutoff,
//                                                           i.e. before the new bundle went live)
//   VideoLesson.lessonSlug  lesson-13…19 → lesson-14…20   (lecture ↔ lesson links)
//
// Assignment rows are left alone on purpose: "Homework N" keeps pointing at lesson-N. Run
// seed-lesson-homework.ts per section afterwards to add Homework 20. The dry run also lists
// anything worth a look by hand (due dates, lecture-tagged assignments, lecture titles,
// old-L12 aces that might also deserve the new L13).
//
// Usage:
//   npx tsx scripts/renumber-grammar-lessons.ts --cutoff 2026-12-13T05:00:00Z            # dry run
//   npx tsx scripts/renumber-grammar-lessons.ts --cutoff 2026-12-13T05:00:00Z --apply    # write ONCE
//
// --cutoff is required: the moment the 20-lesson bundle went live (the web deploy). Attempts
// after it were already recorded under the new numbering and must not move.

const prisma = new PrismaClient();
const OLD = [19, 18, 17, 16, 15, 14, 13]; // top-down so lesson-N+1 is always free first
const slug = (n: number) => `lesson-${String(n).padStart(2, "0")}`;

async function main() {
  const apply = process.argv.includes("--apply");
  const i = process.argv.indexOf("--cutoff");
  const cutoffArg = i > 0 ? process.argv[i + 1] : undefined;
  const cutoff = cutoffArg ? new Date(cutoffArg) : undefined;
  if (!cutoff || Number.isNaN(cutoff.getTime())) {
    throw new Error("Pass --cutoff <ISO time the 20-lesson bundle went live>, e.g. --cutoff 2026-12-13T05:00:00Z");
  }
  console.log(`Cutoff: ${cutoff.toISOString()}  (${apply ? "APPLY" : "dry run"})\n`);

  // Guard against a second --apply: before the cutoff no lesson-20 existed, so pre-cutoff
  // lesson-20 attempts mean the shift already ran.
  const already = await prisma.drillAttempt.count({ where: { slug: slug(20), completedAt: { lt: cutoff } } });
  if (already > 0) {
    console.log(`⚠ ${already} attempt(s) on ${slug(20)} before the cutoff — the renumber appears to have run already. Nothing to do.`);
    return;
  }

  console.log("Rows to shift:");
  let attemptsTotal = 0, linksTotal = 0;
  for (const n of OLD) {
    const a = await prisma.drillAttempt.count({ where: { slug: slug(n), completedAt: { lt: cutoff } } });
    const v = await prisma.videoLesson.count({ where: { lessonSlug: slug(n) } });
    attemptsTotal += a; linksTotal += v;
    console.log(`  ${slug(n)} → ${slug(n + 1)}:  ${a} drill attempt(s), ${v} lecture link(s)`);
  }

  // Things to review by hand (not changed by this script).
  const oldL12Aces = await prisma.drillAttempt.findMany({
    where: { slug: slug(12), completedAt: { lt: cutoff }, total: { gte: 30 } },
    select: { userId: true, correct: true, total: true },
  });
  const acedUsers = new Set(oldL12Aces.filter((x) => x.correct === x.total).map((x) => x.userId));
  console.log(`\nOld Lesson 12 (pronouns + adjectives) aces before the cutoff: ${acedUsers.size} student(s).`);
  if (acedUsers.size) console.log("  They keep the ✦ for the new Lesson 12. Decide whether the new Lesson 13 should be credited too.");

  const assignments = await prisma.assignment.findMany({
    where: { lessonSlug: { in: [12, ...OLD].map(slug) } },
    select: { lessonSlug: true, title: true, dueAt: true, videoId: true, section: { select: { name: true } } },
    orderBy: { lessonSlug: "asc" },
  });
  const flagged = assignments.filter((x) => x.dueAt || x.videoId || (x.title && !/^Homework \d+$/.test(x.title)));
  console.log(`\nLesson assignments 12–19 with a due date, lecture tag, or custom title (review these): ${flagged.length}`);
  for (const x of flagged) {
    console.log(`  ${x.section.name} · ${x.title ?? "(no title)"} → ${x.lessonSlug}` +
      `${x.dueAt ? ` · due ${x.dueAt.toISOString().slice(0, 10)}` : ""}${x.videoId ? " · tagged to a lecture" : ""}`);
  }

  const videos = await prisma.video.findMany({
    where: { title: { contains: "Lesson 1" }, course: { lessonBank: "grammar" } },
    select: { id: true, title: true },
  });
  const renamable = videos.filter((v) => /\bLesson 1[2-9]\b/.test(v.title));
  console.log(`\nLecture titles naming Lesson 12–19 (rename by hand): ${renamable.length}`);
  for (const v of renamable) console.log(`  ${v.id} · ${v.title}`);

  if (!apply) {
    console.log(`\nDRY RUN — would shift ${attemptsTotal} attempt(s) and ${linksTotal} link(s). Re-run with --apply (once).`);
    return;
  }

  await prisma.$transaction(async (tx) => {
    for (const n of OLD) {
      await tx.drillAttempt.updateMany({
        where: { slug: slug(n), completedAt: { lt: cutoff } },
        data: { slug: slug(n + 1) },
      });
      await tx.videoLesson.updateMany({ where: { lessonSlug: slug(n) }, data: { lessonSlug: slug(n + 1) } });
    }
  });
  console.log(`\n✓ Shifted ${attemptsTotal} attempt(s) and ${linksTotal} lecture link(s). Now run seed-lesson-homework.ts <section> --apply to add Homework 20.`);
}

main().catch((e) => { console.error(e); process.exitCode = 1; }).finally(() => prisma.$disconnect());
