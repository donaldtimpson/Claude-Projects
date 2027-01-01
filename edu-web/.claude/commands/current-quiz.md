---
description: End-to-end for the newest lecture — quiz, lecture notes, transcript, YouTube chapters, thumbnail, and community quiz posts, all published
argument-hint: "[course name, e.g. \"Grammar\" or \"Linear Algebra\"]"
---

# /current-quiz

For the newest video in one of Donald's current courses, run the **whole per-lecture pipeline and publish
everything**:

0. the thumbnail for the newest upload — rendered and **uploaded**, first (Donald no longer makes them; decided 2026-12-31)
1. a 10-question quiz — imported, then **published**
2. lecture notes — imported, then **published**
3. the transcript — imported into catalog search
4. YouTube chapter timestamps — **pushed live** to the video description
5. the quiz as 10 YouTube Community Quiz posts, 12h apart — **scheduled live**

Donald has authorized this command to publish end to end (decided 2026-09-24). Don't stop to ask for
review between steps. The dry-runs below are still mandatory, but they are **self-checks**: read the
output or screenshot yourself, and continue unless something is actually wrong.

**Choosing the course.** Several courses can be flagged `isCurrent: true` at once. If `$ARGUMENTS` names a
course, match it against the titles of the `isCurrent` courses (case-insensitive substring, e.g.
"grammar" → "Beginning Grammar (2026)"). If there is no argument and more than one course is current, ask
Donald which one. The target video is that course's video with the most recent `publishedAt`.

Run every `npx tsx` command from the **edu-web repo root**. The scripts use `process.cwd()`.

## Steps

0. **Thumbnail first.** Donald schedules uploads ~24 h ahead, and the thumbnail must be set before the
   publish time. The rest of this command can't see a private video yet (the DB and the transcript
   scripts are public-only), so this step runs before everything else and on its own. It covers the
   channel's recent uploads whatever course `$ARGUMENTS` names. Tools live in `scripts/thumbs/`; see
   CLAUDE.md, "Thumbnails".
   - `npx tsx scripts/thumbs/new-upload.ts --latest` checks the 10 newest uploads, private and scheduled
     ones included, and prints `{ newest, needsThumbnail: [...], skipped: [...] }`. Each video is
     `{ videoId, title, course, lecture, layout, status, privacy, publishAt }`. `needsThumbnail` lists
     every `pending` (scheduled) or `overdue` one (already-uploaded ones, e.g. on a re-run, are `done` and
     left out). `skipped` lists private or unlisted uploads with no `publishAt`: not scheduled, so no
     thumbnail is made; name them in the report as "not scheduled, skipped".
     Empty → go to step 1. Otherwise do the rest of this step **for each video in it** (`{id}` below).
     For an `overdue` video, put **"⚠ {title}: published with no custom thumbnail"** at the top of the
     report.
   - **Captions:** `npx tsx scripts/thumbs/new-upload.ts --captions {id}` (cookie route, works on private
     videos) writes `scripts/thumbs/.cache/captions/{id}.txt`. If it prints `{ captions: null }`, don't
     wait: hook the main topic from the title.
   - **Hook.** Draft 3–5 from the chapter lines in the video's description (if any) and the captions, then
     pick the best. ≤4 words; complements, never repeats, the title; a stranger gets it in a second;
     witty is welcome, crude never. `hookChapter` is a chapter start (`m:ss`; after 10:00 add
     `"late": true`). A video with no chapter lines yet (the usual case, since chapters come in step 10)
     uses `"0:00"`, the main topic.
   - **Picture, by `layout`:**
     - `classroom`: `npx tsx scripts/thumbs/new-upload.ts --frame {id} --chapter <hookChapter>`
       (`run_in_background`, ~5–10 min; the chapter biases the pick toward that part of the lecture).
       It downloads with the Studio profile's cookies and refuses while a Studio script has
       `.yt-profile` open; wait and retry. It prints `{ frame, face, t }`: copy `frame` and `face` into
       the spec (the hook is then placed clear of the face). If it prints `{ fallback: "concept", reason }`,
       use `concept` and give the reason in the report.
     - `concept`: a `diagram` from `DIAGRAM_TYPES` in `lib/thumbs/diagrams.ts` if one fits the lecture,
       otherwise `tex`: one or two KaTeX rows of its key result.
     - `art` (Philosophy, Rome): a PD/CC0 painting or photo from Wikimedia Commons, saved under
       `scripts/thumbs/assets/art/` with a `sources.json` row (source, licence, credit). Never AI imagery.
   - **Spec:** write `scripts/thumbs/specs/new/{id}.json`:
     ```json
     { "videoId": "{id}", "course": "<course>", "lecture": 12, "layout": "classroom",
       "hook": "Nouns have genders?", "hookChapter": "0:00",
       "frame": "scripts/thumbs/assets/frames/{id}.jpg", "face": [0.41, 0.33, 0.07, 0.16], "batch": "new" }
     ```
   - `npx tsx scripts/thumbs/check-specs.ts --batch new` must report 0 errors (a failing hook: pick another).
     "no cached title/description" for an older spec means the cache was cleared: refill it with
     `npx tsx scripts/thumbs/new-upload.ts --video <thatId>` (1 unit).
   - `npx tsx scripts/thumbs/render.ts --spec scripts/thumbs/specs/new/{id}.json` writes
     `scripts/thumbs/.cache/out/{id}.jpg`. Read the JPEG: hook legible and clear of the face.
   - **Upload** (approval is implicit, Donald's decision), listing every id handled in this step:
     `echo '["{id}", ...]' > scripts/thumbs/.cache/approved-new.json`, then
     `npx tsx --env-file=.env scripts/thumbs/upload.ts --batch new --approved scripts/thumbs/.cache/approved-new.json --dry-run`
     (expect one thumbnail per id, 50 units each), then the same without `--dry-run`. It refuses before 2027-01-02
     and honours the 80/day cap. The ledger entry it writes makes the next run's `--latest` say `done`.
     If the real run refuses for the date (before 2027-01-02), say so in the thumbnail lines ("rendered,
     not uploaded: uploads start 2027-01-02") and carry on; the publishAt check-in (step 1) re-runs
     this step and retries the upload.
   - Commit the spec, the frame or art, `scripts/thumbs/assets/sources.json` and
     `scripts/thumbs/ledger.json`, and push.
   - **Thumbnail lines.** Every report this run gives — the final one in step 12 *and* any early stop
     (step 1's handoff below, step 2's "everything exists", step 3's caption check-in) — opens with, per
     video handled here: any overdue warning, the path `scripts/thumbs/.cache/out/{id}.jpg`, the hook,
     the layout (and any fallback reason), and "say 'swap thumbnail' to change it".

1. **Locate the target video.** Run a small Prisma one-off (`scripts/_one-off.ts`, deleted afterwards)
   that lists the `isCurrent: true` courses, picks one as described above, and selects its newest video
   by `publishedAt desc`. Capture the course id, the Prisma `Video.id`, `youtubeVideoId`, the title, and
   `durationSeconds`.
   - **Scheduled upload not on the site yet.** If step 0's `--latest` `newest` is private with a
     `publishAt` still in the future and is not this `youtubeVideoId`, the DB only has the previous
     lecture. This holds on a re-run too, when its thumbnail is already `done`. Then:
     - give the thumbnail lines now (for a `done` one: its status, and the path
       `scripts/thumbs/.cache/out/{id}.jpg` if it is there);
     - carry on with steps 2–12 for this DB video only if step 2 finds something missing;
     - set a one-shot `CronCreate` check-in (`recurring: false`) for about **30 minutes after its
       `publishAt`**, on an off-minute, with the prompt `/current-quiz <that video's course>`: the
       course of the scheduled upload (its title's course, e.g. "Linear Algebra"), not `$ARGUMENTS`, so
       the check-in makes the quiz and notes for the video that is about to go public.
       Say when it is set, and that `CronCreate` jobs live only while this session stays open
       (`/schedule` runs a cloud routine if he's closing it).
   - **Newest upload public but not in the DB yet** (e.g. on that check-in: `--latest`'s `newest` is
     public and newer than what the lookup found): sync first (admin dashboard → Sync YouTube, or
     `POST /api/youtube/sync` with the `x-admin-password` header), then redo the lookup.

2. **Pre-flight: skip what already exists.** Check each target on its own and only produce the missing
   ones. Report what you skip. If every target already exists, stop, after giving step 0's thumbnail
   lines (if any).
   - **Quiz exists if** `scripts/drafts/{videoId}.json` or `scripts/drafts/_imported/{videoId}.json`
     exists, OR the DB has any `QuizQuestion` rows for this video. If the rows exist but are all still
     `isDraft: true`, skip generation but still publish them (step 9) and post them (step 11).
   - **Notes exist if** `scripts/notes/{videoId}.md` exists, OR the DB has a `LectureNote` row. Same
     rule: publish an existing draft note.
   - **Chapters exist if** `scripts/chapters/{youtubeVideoId}.txt` exists. The file is keyed by
     **youtubeVideoId**, and chapters are not stored in the DB.
   - **Community posts exist if** `scripts/community-posts/{youtubeVideoId}.json` exists.

3. **Fetch the transcripts.** Run `npx tsx scripts/fetch-transcripts.ts {courseId}` (plaintext, used for
   the quiz and notes) and `npx tsx scripts/fetch-timed-transcripts.ts --video {youtubeVideoId}` (with
   cue start times, used for chapters). Both are idempotent.
   - **Rate-limited (`HTTP Error 429` on the `en` track)?** Download the auto-caption track directly into
     the scratchpad:
     `yt-dlp --no-update --skip-download --write-auto-sub --sub-lang 'en-orig' --sub-format vtt --output '%(id)s.%(ext)s' 'https://www.youtube.com/watch?v={youtubeVideoId}'`
     (quote the URL, because zsh globs the `?`). Then run it through the scripts' own parsers:
     `stripVtt` from `fetch-transcripts.ts` writes `scripts/transcripts/{youtubeVideoId}.txt`, and
     `parseVtt` from `fetch-timed-transcripts.ts` writes `scripts/transcripts-timed/{youtubeVideoId}.json`.
     Copy those functions into a scratch script rather than importing them, because the scripts run
     `main()` on import.
   - **Captions not generated yet?** This is common for the first few hours after an upload. It shows up
     as "no captions", an empty `.txt` or `[]` marker, or no subtitle track in yt-dlp's output. Do NOT
     write anything. Instead, **set a check-in timer**:
     - Use `CronCreate` with `recurring: false`, pinned about **2 hours** from now on an off-minute (not
       :00 or :30). Set the prompt to `/current-quiz <the same course argument>`.
     - Tell Donald the video, that captions aren't ready yet, and the exact time of the check-in, after
       step 0's thumbnail lines (if any).
     - Stop there. The re-run starts again at step 0 (its thumbnail now says `done`) and skips anything
       already done.
     - If the check-in also finds no captions, set another timer, backing off to about 4 hours. After
       about 24 hours with no captions, stop setting timers and tell Donald. Captions may be disabled on
       the video.
     - `CronCreate` jobs live only while this Claude session stays open. Say so, and mention that
       `/schedule` can run a cloud routine if he's closing the session.
   - Before relying on the plaintext transcript, remove the empty marker file if an earlier run left one.

4. **Read the whole transcript and the references.** The transcript has very long lines, so page through
   it until you know every topic covered. Also read, for tone and structure:
   - the previous lecture's notes (`scripts/notes/`), quiz (`scripts/drafts/_imported/`), and chapters
     (`scripts/chapters/`) for the same course;
   - for **Grammar**, the lesson's source file `content/grammar/lessons/*.json` (Harvey's 1880 text: its
     definitions, practice sets, and answers). Where the lecture and the source differ, follow the
     lecture's terminology, e.g. "possessive case" versus the JSON's "possessive adjective". Mention the
     alternate term in passing.

5. **Generate 10 quiz questions** in the house style of [[feedback-quiz-drafting]] (auto-memory):
   - Mostly conceptual. Use numbers only where the lecture itself worked a clean example.
   - **Distractor parity:** all four options should match in length, specificity, and grammatical shape.
     Read the four options as a row, and normalize any that stand out.
   - **Length parity:** the correct option must never be the longest. Keep option lengths within about
     15–20% of each other, and put nuance in `explanation`.
   - **Honest framing.** Don't name the instructor ("Donald says…"); state the point as the course's
     position.
   - **Pronouns:** use masculine for an arbitrary individual. Use feminine for personification and for
     real, specific women. Judge by context.
   - Use **BC/AD**, never BCE/CE.
   - **Plain unicode math, never `$…$`.** The quiz player doesn't render LaTeX. Grep the JSON for `$`
     before importing; any hit is a bug.
   - **Every question stands alone.** Questions get pulled at random for review and refreshers, so each
     must make sense with no other question and no lecture context. Never refer to another question
     ("the previous question", "the same matrix", "this circuit"). Restate any matrix, vector, or setup
     inside the prompt, and define symbols like T, A, or u there too.
   - Spread `correctIndex` across 0–3.
   - **Keep every prompt ≤ 140 characters.** Community posts carry the prompt in the caption, and the
     scheduler warns above 140.
   - Explanations: match the course. Linear Algebra and Grammar use them. University Physics leaves them
     `""`.

6. **Generate the lecture notes.** This is always part of the run. Follow `scripts/lecture-notes-style.md`
   exactly:
   - the four sections `## Overview` / `## Key Concepts` / `## Worked Example` / `## Summary`;
   - aligned equation blocks with `$$` at column 0, never stacked `$$`;
   - `\tan^{-1}` rather than `\arctan`;
   - in the worked example, the equation first, then the substitution;
   - no instructor name and no meta-references.
   See also [[feedback_math_notation]]. Write the notes to `scripts/notes/{videoId}.md`, named by the Prisma
   `Video.id`.
   - **Silently correct verbal and arithmetic slips** ([[feedback_transcript_corrections]]). Check every
     worked computation yourself, because board arithmetic in the transcript is sometimes wrong. Say in the
     final report what you corrected, but never in the notes.
   - **Grammar** keeps the four headers. Its `## Worked Example` holds the lesson's practice sets, worked
     with answers (`**Part (a): …**` numbered lists, as in earlier lessons).
   - **Humanities (e.g. History):** "Worked Example" doesn't fit. Those courses need the adapted sections
     (Overview / Key Themes & Figures / Notable Episode / Summary), and `validate-notes.ts` must be relaxed
     first. Flag this and skip only the notes; carry on with everything else.

7. **Generate chapter timestamps.** Follow `scripts/lecture-chapters-style.md`, working from the TIMED
   transcript.
   - Choose about 10–12 genuine topic shifts. Long, example-dense lectures can use up to about 16.
   - The first chapter is `0:00`. Every timestamp must snap to a real segment `start`, run strictly
     ascending, sit at least about 45 seconds apart, and avoid the final ~3 minutes.
   - Titles are terse (2–6 words), in sentence case, with plain unicode math.
   - **Never** copy the description's `VIDEO CONTENTS` outline.
   - Write to `scripts/chapters/{youtubeVideoId}.txt`. To find timestamps, grep phrases across adjacent
     segments of the JSON and print the segments around each candidate.

8. **Write the quiz draft file** to `scripts/drafts/{videoId}.json` (`videoId` is the Prisma `Video.id`):
   ```json
   { "scope": "video", "videoId": "<Prisma Video.id>",
     "questions": [{ "prompt": "...", "options": ["A","B","C","D"], "correctIndex": 0, "explanation": "..." }] }
   ```

9. **Validate, import, and publish.**
   - **Quiz:** `npx tsx scripts/import-drafts.ts --dry-run`, which should report `would insert 10`. Then
     run `npx tsx scripts/import-drafts.ts`, and afterwards
     `mv scripts/drafts/{videoId}.json scripts/drafts/_imported/`.
   - **Notes:** `npx tsx scripts/validate-notes.ts`, then `npx tsx scripts/import-notes.ts`.
   - **Transcript:** `npx tsx scripts/import-transcripts.ts --video {youtubeVideoId}`, which makes the
     lecture searchable.
   - **Publish both:** run a one-off Prisma script that calls `quizQuestion.updateMany` and
     `lectureNote.updateMany` with `{ where: { videoId, isDraft: true }, data: { isDraft: false } }`, then
     delete the script. The lecture page reads the DB dynamically, so nothing needs revalidating.

10. **Push the chapters live.**
    - Run `npx tsx scripts/validate-chapters.ts`.
    - Run `npx tsx scripts/push-chapters.ts --video {youtubeVideoId} --dry-run`. Check that the existing
      description is untouched and the `Chapters` block is appended or replaced.
    - Then run `npx tsx scripts/push-chapters.ts --video {youtubeVideoId}`.
    - This needs `YOUTUBE_OAUTH_*` in `.env`. If it's missing, tell Donald to run
      `scripts/youtube-auth.ts` and carry on with step 11.

11. **Schedule the community quiz posts.** The quiz is published by now, so run this in the same pass.
    - **Avoid slot collisions.** Read the `scheduled[].when` values in every
      `scripts/community-posts/*.json`. The default start is tomorrow 9:00 AM, with posts at 9 AM and
      9 PM. If another lecture's posts overlap that window, offset the new set by 6 hours with
      `--start "YYYY-MM-DD 15:00"` so the two sets alternate at 3 AM/3 PM. Precedent: Grammar Lesson 3
      and Lesson 5.
    - **Dry run:** `npx tsx scripts/post-quiz-community.ts --video {youtubeVideoId} [--start …] --dry-run`.
      Check the printed plan, including any `warnings:` line (for example, a prompt over 140 characters).
      Fix problems in the DB and in the `_imported` JSON, then re-run the dry run. Read the newest
      screenshot in `scripts/community-debug/` to confirm the prompt, options, correct-answer mark,
      explanation, and scheduled date.
    - **Live:** run the same command without `--dry-run`, using `run_in_background` because it takes a few
      minutes. It writes the marker `scripts/community-posts/{youtubeVideoId}.json`. If it aborts
      partway, resume with `--from <n>` and the same `--start`.
    - If the login session is missing, tell Donald to run `npx tsx scripts/yt-community-auth.ts`. Selectors
      are fragile; see CLAUDE.md, "Community quiz-post scheduler".

12. **Report back** with:
    - the course and video;
    - the quiz (10 published) and the notes (published);
    - the transcript (searchable);
    - the chapters (count, pushed);
    - the thumbnail from step 0 (path `scripts/thumbs/.cache/out/{id}.jpg`, hook, layout, and any fallback), with
      "say 'swap thumbnail' to change it";
    - the community posts (first-to-last schedule, and any offset used);
    - any slips you silently corrected in the notes;
    - anything skipped, and why.
    Include the lecture URL `https://timpson-lyceum.vercel.app/courses/{courseId}/{videoId}` and point to
    YouTube Studio → Content → Posts → Scheduled for last-minute edits.

## Notes

- This command is the per-lecture autopilot for the pipelines documented in `edu-web/CLAUDE.md`: the
  quiz-draft, lecture-notes, YouTube chapters, catalog search, and community quiz-post scheduler sections.
- `yt-dlp` must be installed (`brew install yt-dlp`).
- The derived files (`scripts/drafts/`, `notes/`, `chapters/`, `transcripts*/`, `community-posts/`) are
  gitignored. The only commit a normal run makes is step 0's thumbnail spec, asset and ledger.
- **Swap thumbnail:** when Donald asks, redo step 0 for that video with a different hook, frame or
  layout, re-render, and upload again (the ledger allows a changed image).
