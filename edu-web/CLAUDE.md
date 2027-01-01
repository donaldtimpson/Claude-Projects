# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Educational course website for Donald Timpson (@donaldDtimpson on YouTube). Surfaces YouTube playlists as courses, with per-video quizzes and per-playlist tests, lecture notes, transcript search, and procedural practice drills. Admin UI for authoring content. Students have accounts (NextAuth) with persisted quiz scores, progress tracking, spaced-repetition review, gamification (badges/streaks/leaderboard), threaded discussion, and a live-class registration + gradebook layer.

## Repo layout

This is the **web app**, at `Claude-Projects/edu-web/` (renamed from `edu-platform`; the Vercel
project's Root Directory must be `edu-web`). A native **iOS app** lives in the sibling
`Claude-Projects/edu-ios/` (SwiftUI). Both are in the one git repo (root = `Claude-Projects`).

The iOS app consumes a **token-based mobile API** exposed here under `app/api/mobile/v1/*`
(Bearer JWT via `lib/mobile-auth.ts`, reusing the same `User` store as web NextAuth through
`lib/auth-core.ts`; shared engagement logic in `lib/services/activity.ts`; offline-write dedup via
`lib/mobile/idempotency.ts` + the `IdempotencyKey` table). This is separate from the web's cookie
session and admin auth. (An earlier React Native / Turborepo experiment was parked on the
`mobile-app-monorepo` branch — this repo is a plain single Next.js app, not a monorepo.)

## Commands

```bash
npm run dev          # start dev server at localhost:3000
npm run build        # production build
npx tsc --noEmit     # type check without building
npx prisma migrate dev --name <name>   # apply schema changes + regenerate client
npx prisma generate  # regenerate client after schema edits without migrating
npx prisma studio    # browser-based DB viewer
```

> **Migrations in this Claude Code env:** `migrate dev` needs a TTY, which isn't available here.
> Hand-write the migration SQL under `prisma/migrations/<timestamp>_<name>/migration.sql` (edit
> `schema.prisma` to match), then `npx prisma migrate deploy && npx prisma generate`. Local + prod
> share the one Supabase DB, so a migration hits production immediately — make it additive/backward-safe.
> `migrate` connects through `DIRECT_URL` (the session pooler); the app uses `DATABASE_URL` (transaction pooler).

## Environment Variables (`.env`)

```
DATABASE_URL        # Supabase transaction pooler (port 6543, ?pgbouncer=true) — used by the app
DIRECT_URL          # Supabase session pooler (port 5432) — used by `prisma migrate` (db.*.supabase.co is IPv6-only)
YOUTUBE_API_KEY     # Google Cloud — YouTube Data API v3 (READ-ONLY: playlist/video sync)
YOUTUBE_CHANNEL_ID  # UCxxxxxxxxxxxxxxxxxxxxxxxx (not the handle, the ID)
ADMIN_PASSWORD      # Password for /admin area
NEXTAUTH_SECRET     # NextAuth JWT signing secret (student accounts)
NEXTAUTH_URL        # Base URL for NextAuth callbacks (e.g. http://localhost:3000)
NEXT_PUBLIC_SITE_URL # Optional — absolute base URL for share links/metadata (falls back to a default)

# OAuth — only needed to WRITE to YouTube (the chapters pipeline). Set the first
# two from a "Desktop app" OAuth client; mint the third via scripts/youtube-auth.ts.
YOUTUBE_OAUTH_CLIENT_ID
YOUTUBE_OAUTH_CLIENT_SECRET
YOUTUBE_OAUTH_REFRESH_TOKEN
```

## Architecture

**Stack:** Next.js (App Router) · Prisma 6 · PostgreSQL (Supabase) · Tailwind CSS

> Note: local runtime is **Node 22** (`.nvmrc` = 22, `engines.node` = "22.x"). On **Prisma 6** (6.19.3) as of 2026-07-01. `@prisma/client` and `prisma` must stay on the same 6.x line. Since the Dec 2026 move to Supabase there is **no driver adapter**: `lib/db.ts` is a plain `new PrismaClient()` (Rust engine) over the transaction pooler, same as the CLI scripts.
>
> Prisma **7** is the current latest but is a scoped migration deferred on purpose: it swaps to the `prisma-client` generator (ESM output + required `output` path) and would rewrite the `@prisma/client` import in ~27 files. Do it on its own and re-run the read-only DB smoke test against the shared DB.

**Database models** (`prisma/schema.prisma`):
- `Course` — mirrors a YouTube playlist (`youtubePlaylistId` unique key)
- `Video` — mirrors a playlist item (`youtubeVideoId` unique key, `position` for ordering)
- `QuizQuestion` — belongs to either a `Video` (per-video quiz) OR a `Course` with `videoId: null` (playlist test), never both. `isDraft: true` hides the question from students; admin still sees it with a "Draft" badge + Publish button.
- `LectureNote` — Markdown study notes, 1:1 with `Video` (unique `videoId`). Same `isDraft` gate as `QuizQuestion`. See the lecture-notes pipeline section below.
- `Transcript` — plaintext + timed segments per `Video`, powers catalog search (see that section).
- `Comment` — per-`Video` discussion, single-level threaded (`parentId` self-relation; soft-delete via `deletedAt` when a comment has replies).
- **Student accounts & gamification:** `User`/`Session` (NextAuth credentials), `QuizAttempt` (persisted scores), `VideoProgress` (watched state), `UserAchievement` (badges), `QuestionReview` (spaced repetition), `DrillAttempt` (practice drills). See the drills / spaced-repetition sections and `lib/gamification/`.
- **Classroom layer:** `Section`, `Enrollment`, `Assignment`, `ProblemSet`, `Submission` — live-class registration, rostering, homework, and the weighted gradebook. See "Problem sets & solutions" below.
- `ProblemSetVideo` — many-to-many join marking which lectures a problem set covers.
- **Catalog structure:** `Category`/`CourseCategory` (subject grouping), `CourseLink` (course dependency graph / `/map`), `Resource`/`CourseResource`, `Announcement`.

**Key lib files:**
- `lib/db.ts` — Prisma client singleton (safe for hot reload in dev)
- `lib/youtube.ts` — YouTube Data API v3 client; `fetchChannelPlaylists()` and `fetchPlaylistVideos(playlistId)` handle pagination automatically
- `lib/admin-auth.ts` — password comparison helper

**Admin auth:** Cookie-based (`admin_auth`). `proxy.ts` (Next 16's renamed middleware convention — exports a `proxy` function) guards all `/admin/*` routes, redirecting to `/admin/login` if the cookie is missing or wrong. The cookie is set by `POST /api/admin/login` and cleared by `DELETE` on the same route.

**Student auth (separate from admin):** NextAuth with a `CredentialsProvider` (email + bcrypt), JWT sessions, sign-in at `/auth/signin`, sign-up at `/auth/signup` (`lib/auth.ts`). `session.user.id` is the canonical current-user id used across server components, API routes, and server actions (`getServerSession(authOptions)`).

**YouTube sync:** `POST /api/youtube/sync` (requires `x-admin-password` header) fetches all channel playlists then all videos per playlist, upserting into `Course` and `Video` tables. Called from the admin dashboard's Sync button (`app/admin/SyncButton.tsx`).
- **Public videos only:** `fetchPlaylistVideos` drops anything whose `privacyStatus` isn't `public`
  (the API key already hides private/deleted videos but returns unlisted ones). Sync never deletes
  rows (that would cascade away quizzes, notes and progress); the response's `notPublic` list names
  lectures on the site that are no longer public in their playlist, for a human to deal with.
- **New rows take the video's own `publishedAt`**, not the playlist item's (that's the date it was
  added to the playlist; a lecture re-added later would sort last, since course pages order by it).
- **Descriptions are stored without the YouTube header block** (`📘 Free notes…` / `▶️ Full course…` /
  `⏭️ Next lecture…` / `📱 Take the course with you…`, see `lib/video-description.ts`): it links back
  to the site itself and would pollute search. The lecture page and mobile API strip it again at
  read time. Descriptions are rewritten on every sync, so YouTube edits show after the next Sync.

**Quiz flow (public):** `app/(site)/courses/[courseId]/[videoId]/QuizPlayer.tsx` is a client component that handles all quiz state locally (no server round-trips during answering). The final score is persisted for signed-in students via `saveQuizAttempt` (`lib/actions.ts`) into `QuizAttempt`, which also drives gamification (badges/streaks/leaderboard).

**Quiz authoring (admin):** `app/admin/QuizEditor.tsx` is a shared client component used by both the per-video editor (`/admin/courses/[courseId]`) and the playlist test editor (`/admin/test/[courseId]`). It reads the admin password from the cookie to attach to API calls.

## Database (Supabase free plan)

Moved from Neon to **Supabase** on 2026-12-22 (project `timpson-lyceum`, ref `xaakeyyyqrqaaokwwuqb`,
AWS us-east-1). Why and how: `DATABASE_MIGRATION.md`. Supabase's free plan has no awake-hours
meter; its limits are 500 MB of data (we use ~60 MB) and **pausing after a week without activity**
(the nightly backup Action, `.github/workflows/db-backup.yml`, touches it daily). No backups on the
free plan — the nightly Action is our only one.

- **Data API is off** (Integrations → Data API) and the `anon`/`authenticated` roles have no grants
  on `public` (incl. default privileges). Prisma connects as `postgres`. Keep both that way: every
  table lives in `public`, and RLS is off (Advisors will flag it; it only matters for the Data API).
- **Connections:** `DATABASE_URL` = transaction pooler (6543, `?pgbouncer=true`) for the app;
  `DIRECT_URL` = session pooler (5432) for `prisma migrate`. The `db.<ref>.supabase.co` direct host
  is IPv6-only and unreachable from here. Postgres CLI tools: `/opt/homebrew/opt/libpq/bin/` (keg-only).
- **`pg_trgm`** lives in `public` (search's fuzzy fallback calls `word_similarity` unqualified).
  `pg_dump --schema=public` does not carry extensions — recreate it by hand after any restore.

### Keep reads cheap anyway

The guard rails below were built when Neon billed by awake time (Nov 2026 went over and the site
was down for days). They no longer save money, but they keep pages fast and the DB quiet — keep them.

- **Public reads go through the data cache** (`lib/cache.ts`, loaders in `lib/catalog.ts`): home,
  course, lecture, category, map pages, search, leaderboard (5-min timer). Per-viewer data
  (progress, enrollment, blocks) stays live. New public pages should add a loader there rather
  than query `db` directly.
- **Freshness is automatic:** a Prisma extension in `lib/db.ts` expires the `catalog` tag on any
  write to a model in `CATALOG_MODELS`. Writes from CLI scripts (separate client) show up within
  an hour. Add a model to `CATALOG_MODELS` if a cached page starts showing it.
- **Crawlers:** `lib/bots.ts` is the one block list. `app/robots.ts` asks those bots to stay out
  (and keeps every bot off per-user, query and print pages); `proxy.ts` hard-403s them, since
  robots.txt is only advisory and new bots aren't on it.
- **Vercel Firewall (dashboard, not code):** Bot Protection = **Challenge** and AI Bots = **Deny**,
  set 2026-12-05. A `curl` to the site gets a 429 challenge; that's expected — use a browser, or a
  Vercel bypass, to test production. Native apps can't solve the challenge, so a custom rule
  **"Mobile API"** (path starts with `/api/mobile/` → Bypass) lets iOS/Android through; without it
  the apps fail to load. Any new non-browser client needs the same treatment. Firewall changes are
  drafts until `vercel firewall publish` (run from `edu-web/`; it asks a human to confirm).
- **Finding the culprit:** the Hobby plan's `vercel logs` only reaches back 30 min; use the dashboard:
  Observability → **AI Traffic** (bots by name) and **CDN Requests** (by route).

## Design system & theming (dark default + light)

Everything lives in `app/globals.css`; follow it rather than inventing per-page styles.

- **Type:** `font-sans` = Source Serif 4 (reading text), `font-ui` = Inter (labels, metadata,
  buttons, chips; every `text-xs` is set in Inter automatically), `font-display` = Cinzel (section
  titles and the header wordmark only, never small or on buttons). Page titles are serif bold
  (`text-2xl font-bold`); card titles serif semibold.
- **Components:** `.section-title` (Cinzel caps + gold bar + rule) for every section heading;
  `.eyebrow` for small uppercase labels. Buttons are `font-ui font-semibold`, sentence case:
  primary `bg-gold-500 hover:bg-gold-400 text-crimson-950`; secondary
  `bg-btn hover:bg-btn-hover border border-crimson-700`; disabled
  `disabled:bg-crimson-800 disabled:text-parchment-dim/70`. Bordered inputs and choice buttons use
  `bg-field`. Bordered `bg-crimson-900` cards get the theme's shadow automatically.
- **Color tokens are roles, not hues:** `crimson-950` page · `900` card · `800` tint/track/table
  header · `700` rule · `600` strong rule; `parchment` text · `parchment-dim` secondary;
  `gold-*` = the accent (gold in dark, crimson in light: links, primary fills, focus);
  `ornament` = decorative gold in both themes (bars, rules). Never put gold *text* on a light
  surface by hand; use the tokens. Status colors (Tailwind green/amber/red) are remapped to
  brand-tuned shades in both themes; grade tiers are green ≥90, `text-amber-300` 70–89, red <70 (dark amber is an orange-amber, #eda25a, so it never reads as the gold accent).
  Scores/points are ink (`text-parchment`), not accent.
- **Scopes:** light is `html[data-theme="light"]` (warm paper page, white cards, crimson accents,
  gold only as ornament, built to project). `data-theme="dark"` keeps an element dark in both
  themes (site header, admin sidebar); `data-theme="print"` pins `(print)` pages to the fixed
  brand palette. `components/ThemeToggle.tsx` switches and remembers the theme.

## Route Map

Public pages live under the `app/(site)/` route group; the table lists paths as seen by users.
Feature-specific routes are also documented in each feature's section below — this is the orientation map, not an exhaustive list.

| Route | Purpose |
|---|---|
| `/` | Course grid (catalog reads cached — see "Keep reads cheap anyway" above) |
| `/courses/[courseId]` | Video list, resources, problem sets + playlist test CTA |
| `/courses/[courseId]/[videoId]` | YouTube embed, video quiz, notes, threaded discussion |
| `/courses/[courseId]/test` | Full playlist test |
| `/categories/[slug]` · `/map` | Subject grouping · course dependency graph |
| `/dashboard` · `/leaderboard` · `/leaderboard/[handle]` | Student home · gamification leaderboard + profiles |
| `/review` · `/drills` · `/drills/[slug]` | Spaced-repetition review · practice drills |
| `/search` | Full-text catalog + transcript search |
| `/auth/signin` · `/auth/signup` | Student NextAuth pages |
| `/admin` | Dashboard: course list + Sync YouTube button |
| `/admin/login` | Password login |
| `/admin/courses/[courseId]` | Per-video quiz + notes editor |
| `/admin/test/[courseId]` | Playlist test editor |
| `/admin/{categories,resources,links,problem-sets,classes,announcements,achievements,drills,comments}` | Admin management areas |
| `POST /api/youtube/sync` | Sync playlists+videos from YouTube |
| `GET/POST /api/quiz` · `PATCH/DELETE /api/quiz/[id]` | Quiz question CRUD |
| `GET/POST /api/comments` · `DELETE /api/comments/[id]` | Discussion comments + replies |
| `GET/PUT /api/notes` · `PATCH/DELETE /api/notes/[id]` | Lecture notes |
| `GET /api/search` | Search backend (`lib/search.ts`) |
| `POST/DELETE /api/admin/login` | Set / clear admin auth cookie |
| `/api/auth/[...nextauth]` · `POST /api/auth/signup` | NextAuth handlers · student registration |

Other API routes exist under `app/api/` (categories, resources, announcements, admin course links/offerings) — grep there for the full set.

## Setup After Clone

1. Set the env vars above in `.env` (at minimum `DATABASE_URL`, `NEXTAUTH_SECRET`, `NEXTAUTH_URL`, `ADMIN_PASSWORD`, and the YouTube read keys)
2. `npx prisma migrate deploy && npx prisma generate` (or `migrate dev --name init` on a fresh local DB with a TTY)
3. `npm run dev`
4. Go to `/admin`, log in, click **Sync YouTube**

## Quiz-draft generation pipeline (`scripts/`)

Free workflow for backfilling quizzes across the YouTube back catalog without paying for the Anthropic API. The "LLM" is Claude in a session — read transcript + exemplars from context, write draft JSONs, no external API call.

**Setup (once per machine):**
- `brew install yt-dlp`
- DB must have the `isDraft` column applied (`npx prisma migrate dev`)

**Workflow:**

1. `npx tsx scripts/export-exemplars.ts` — writes `scripts/exemplars.json` with every published `QuizQuestion`. Used as few-shot style guide.
2. `npx tsx scripts/fetch-transcripts.ts [courseId]` — uses yt-dlp to pull YouTube auto-captions for every `Video` (or just one course's videos), strips VTT to plaintext, caches at `scripts/transcripts/{youtubeVideoId}.txt`. Idempotent — skips existing files.
3. **Ask Claude in a session: "generate drafts for course X"**. Claude reads the relevant `scripts/transcripts/*.txt` files + `scripts/exemplars.json` and writes one `scripts/drafts/{videoId}.json` per video. JSON shape:
   ```json
   { "scope": "video", "videoId": "<Prisma Video.id, NOT youtubeVideoId>",
     "questions": [{ "prompt": "...", "options": ["A","B","C","D"], "correctIndex": 0, "explanation": "..." }] }
   ```
   For playlist tests use `{ "scope": "course", "courseId": "...", "questions": [...] }`.
4. `npx tsx scripts/import-drafts.ts --dry-run` (preview), then drop the flag to insert. Inserts as `isDraft: true`. Idempotent at the file level — skips a draft file if any drafts already exist for that video/course.
5. Review/edit/publish in `/admin/courses/{id}` or `/admin/test/{id}`.

**Public reads** (video page, course test page, attempt review, `_count` badges, `GET /api/quiz`) all filter `isDraft: false`. Admin SSR pages and `GET /api/quiz?includeDrafts=true` (admin-only) include drafts.

`scripts/transcripts/`, `scripts/drafts/`, `scripts/exemplars.json`, `scripts/bank-*.json` should be gitignored — high churn, not source of truth.

## Consistent quizzes across repeated offerings

Several subjects were taught multiple times (same textbook, different years) with non-aligned lectures. To
keep the un-quizzed offerings consistent with the one that's already done, **reuse the finished offering's
questions verbatim wherever a topic matches**, keyed by topic — NOT by lecture number (a sibling lecture may
merge two anchor lectures or split one across two). 10 per lecture, 30 per course test (was 20 before
2026-06-05; the extra 10 weight later-course material to balance coverage).

1. **Anchor = the already-published offering.** Its questions are the canonical bank.
   `npx tsx scripts/export-exemplars.ts --course <anchorCourseId> --out scripts/bank-<subject>.json`
   writes the bank topic-ordered (by `lecturePosition`), so each question shows its source lecture.
2. `npx tsx scripts/fetch-transcripts.ts <siblingCourseId>` (pre-`touch` review/no-material videos to skip).
3. **Map sibling→anchor by TOPIC.** If sibling lectures are topic-titled, map from titles. If generic
   ("Lecture N"), first run a read-only "mapper" subagent that reads the sibling transcripts and returns a
   `sibling-position → anchor-position` table (the anchor's topic arc, derived from the bank, guides it).
4. **Partition into batches with DISJOINT anchor pools** (each anchor lecture owned by exactly one batch) so
   parallel drafting agents can't reuse the same anchor question twice. Each agent: read transcript → confirm
   the real topic (mapper guesses are often wrong — the agent MUST verify from the transcript) → reuse
   matching anchor questions verbatim → author new (house style) only to fill to 10 or for sibling-only
   topics. Cap: each anchor question reused at most once across the sibling.
5. **Course test:** reuse the anchor's 20 only for topics the sibling actually covered; author replacements
   for topics it skipped (e.g. a sibling that stops before integration). Don't test uncovered material.
6. **Validate before import** (a node script): 10 per video file / 10·20·30 per course file, 4 options, 0 instructor-name mentions,
   no intra-course duplicate prompts, and the correct answer is never the conspicuously-longest option
   (reused anchor questions are exempt — they're already-reviewed canon; only rebalance NET-NEW ones).
   Then `import-drafts.ts --dry-run`, import, review in `/admin`, publish.

**Gotcha:** before importing a new sibling's drafts, move the previous sibling's `scripts/drafts/*.json`
into `scripts/drafts/_imported/`. `import-drafts.ts` is idempotent only against existing *drafts* — if the
prior batch was already *published* (isDraft:false), it would re-insert duplicates. (`import-drafts.ts` reads
only top-level `scripts/drafts/*.json`, not the `_imported/` subdir.)

Reuse rate tracks how aligned the offerings are: clean re-teaches (e.g. Calculus 2021, DM 2022) hit ~85–95%;
reordered/divergent ones (e.g. DM 2019/2020, which add group theory / Fermat / relativity not in the anchor)
land ~50–55% with the rest authored new and topic-appropriate.

## Lecture-notes generation pipeline (`scripts/`)

Same zero-API-cost, human-in-the-loop shape as the quiz pipeline. Notes live in the `LectureNote` model
(1:1 with `Video`, unique `videoId`) behind the same `isDraft` gate: imported as drafts, reviewed in
`/admin`, then published. Public reads (`app/(site)/courses/[courseId]/[videoId]/page.tsx`,
`GET /api/notes`) show a note only when `isDraft: false`; the admin course page and
`GET /api/notes?includeDrafts=true` include drafts.

**Workflow:**

1. `npx tsx scripts/fetch-transcripts.ts [courseId]` — reuse the quiz pipeline's transcript cache at
   `scripts/transcripts/{youtubeVideoId}.txt` (already populated for most of the catalog).
2. **Ask Claude in a session: "generate lecture notes for course X"**. Claude reads the relevant
   `scripts/transcripts/*.txt` and writes one Markdown file per lecture to `scripts/notes/{videoId}.md`
   (filename = Prisma `Video.id`, **not** youtubeVideoId). Source = transcript backbone + well-established
   subject knowledge to fix obvious mis-transcriptions; no textbook-PDF ingestion. Structured format,
   four sections required by the validator:
   ```markdown
   ## Overview
   ## Key Concepts        (term → definition bullets)
   ## Worked Example       (numbered steps; LaTeX math via $…$ / $$…$$ renders with KaTeX)
   ## Summary              (takeaway bullets)
   ```
3. `npx tsx scripts/validate-notes.ts` (structure + instructor-name check) → `npx tsx scripts/import-notes.ts --dry-run`
   (preview) → drop the flag to insert as `isDraft: true`. Idempotent: skips a file if a note already
   exists for that video.
4. Review/edit/publish per video in `/admin/courses/{id}` (the `NotesEditor` above each video's quiz).

`scripts/notes/` is gitignored (derived, not source of truth — the DB is).

| Route added | Purpose |
|---|---|
| `GET /api/notes?videoId=` | Fetch a video's note (drafts hidden unless admin + `includeDrafts=true`) |
| `PUT /api/notes` | Upsert note content for a video (creates as draft) |
| `PATCH/DELETE /api/notes/[id]` | Publish/unpublish (toggle `isDraft`) or delete |

## YouTube chapters pipeline (`scripts/`)

Generate chapter timestamps from a lecture's transcript and write them into the **YouTube video
description** via the official Data API v3 (`videos.update`, `part=snippet`). Same
generate → review → push shape as the quiz/notes pipelines. Editing descriptions is
API-sanctioned (unlike community/quiz posts, which have no API — see the parked idea).

**Auth:** the read path (`lib/youtube.ts`) uses the read-only `YOUTUBE_API_KEY`. WRITING needs
**OAuth 2.0** (`youtube.force-ssl` scope). One-time setup: create a "Desktop app" OAuth client
in the same Google Cloud project, put its id/secret in `.env` as `YOUTUBE_OAUTH_CLIENT_ID` /
`_CLIENT_SECRET`, then `npx tsx scripts/youtube-auth.ts` (loopback consent flow) writes
`YOUTUBE_OAUTH_REFRESH_TOKEN`. Set the consent screen to **In production** so the refresh token
is long-lived (Testing-mode tokens expire after 7 days). Helpers live in `lib/youtube-oauth.ts`.

**Gotcha:** `videos.update` with `part=snippet` REPLACES the snippet, so `updateVideoDescription`
fetches the full snippet and resends title/categoryId/tags/languages, swapping only the
description.

**Workflow:**

1. `npx tsx scripts/fetch-timed-transcripts.ts [courseId]` — like `fetch-transcripts.ts` but
   keeps cue start times, writing `scripts/transcripts-timed/{youtubeVideoId}.json` as
   `[{ start, text }]` (the plaintext pipeline strips timecodes). Idempotent.
2. **Ask Claude in a session: "generate chapters for course X"** — reads the timed transcript +
   `scripts/lecture-chapters-style.md`, picks ~5–12 topic-shift breakpoints snapped to real cue
   starts, writes `scripts/chapters/{youtubeVideoId}.txt` (one `0:00 Title` line per chapter).
3. `npx tsx scripts/validate-chapters.ts` — enforces YouTube's clickable-chapter rules (first
   stamp `0:00`, ≥3, strictly ascending, each ≥10s, last within the video's `durationSeconds`).
4. `npx tsx scripts/push-chapters.ts <courseId|--video <id>> --dry-run` — prints the proposed
   description; drop `--dry-run` to push live. The chapters go in a managed block under a
   `Chapters` header; re-pushing replaces that block in place (idempotent, non-destructive to
   the rest of the description). `videos.update` is 50 quota units (10k/day default).
   A video whose description already has a hand-written timestamp list is skipped; if that list is
   wrong (e.g. copied from another lecture), add `--replace-preexisting` to swap it for the managed
   block. Either way the metadata-refresh header and summary above it are left alone.

`scripts/transcripts-timed/` and `scripts/chapters/` are gitignored (derived/ephemeral).

`/current-quiz` (`.claude/commands/current-quiz.md`) runs this end to end for the newest lecture —
quiz, notes, transcript, chapters pushed live, and community quiz posts scheduled — publishing
everything without a review gate (Donald's call, 2026-09-24). If captions aren't ready yet it sets a
one-shot `CronCreate` check-in and re-runs itself later.

**Future:** optionally persist chapters to render clickable seek points on the on-site lecture page.

## Course descriptions (`scripts/push-course-descriptions.ts`)

`Course.description` is **not** editable in the DB in any lasting way: `POST /api/youtube/sync`
overwrites it from the YouTube playlist description on every run, so a direct DB edit is silently
undone the next time anyone hits Sync. The **playlist is the source of truth**, and the durable way
to change a course blurb is to write the playlist.

Source text lives in `scripts/course-descriptions/{youtubePlaylistId}.txt` — one file per course,
and **committed** (unlike the derived `scripts/chapters/`, `notes/`, `transcripts/` caches, this is
hand-authored). A playlist with no file is left alone.

```bash
npx tsx scripts/push-course-descriptions.ts --dry-run              # always first
npx tsx scripts/push-course-descriptions.ts
npx tsx scripts/push-course-descriptions.ts --playlist <id>
```

Then re-sync so the DB picks it up (admin dashboard → Sync YouTube, or `POST /api/youtube/sync`
with the `admin_auth` cookie).

**Gotchas.** `playlists.update` with `part=snippet` REPLACES the snippet and *requires* the title,
so `updatePlaylistDescription` (`lib/youtube-oauth.ts`) re-reads and resends it — same shape as
`updateVideoDescription`. And the write is visible to the OAuth read path immediately but takes a
minute or two to reach the API-key path `fetchChannelPlaylists` uses, so a sync fired straight after
a push can pull the *old* text; re-run the sync if a description doesn't change.

Descriptions are read by students in two places with different tolerances: YouTube (where a
"visit the site for extra materials" link at the *end* is useful) and the iOS course screen (which
leads with the description, so a bare URL on line one looks like a bug). Write for both — lead with
the course, put links last.

## Catalog search (`lib/search.ts`, `scripts/`)

Global full-text search across courses, lectures, published notes, and **transcripts** — so a topic
can be found by what was *said*, not just titles. The header `SearchBox` (`components/SearchBox.tsx`,
wrapped in `<Suspense>` in `SiteHeader.tsx`) is a **live type-ahead dropdown**: debounced fetches to
`GET /api/search?q=` show results as you type (spinner + arrow-key nav); it lives in the persistent
layout header, so results survive navigation (re-focus after a mis-click → they're still there).
Enter / "see all" goes to the full `/search?q=` page (`app/(site)/search/page.tsx`, with a route
`loading.tsx` skeleton). Everything calls `searchCatalog()` in `lib/search.ts`.

- **Storage:** `Transcript` model (1:1 with `Video`): `content` (plaintext) + `segments` (timed
  `[{start,text}]` JSON, when available). Public, no draft gate.
- **Backend:** Postgres FTS via GIN expression indexes (`to_tsvector('english', …)`) added in the
  `add_transcript_and_fts` migration; queried with raw SQL (`websearch_to_tsquery` + `ts_rank` +
  `ts_headline`). The to_tsvector expressions in `lib/search.ts` must match the index expressions.
- **Deep-link to the moment:** a transcript hit's earliest matching segment → `?t=<seconds>` on the
  lecture link; the lecture page passes it as `?start=` to the YouTube embed. Lectures lacking timed
  segments still match (plaintext) and link to the top.
- **Import (required — transcript files are gitignored, not deployed):**
  `npx tsx scripts/fetch-transcripts.ts [courseId]` (plaintext) and `fetch-timed-transcripts.ts`
  (timed) populate the caches, then `npx tsx scripts/import-transcripts.ts [--dry-run]` upserts them
  into the `Transcript` table (idempotent; keyed by youtubeVideoId). Re-run after syncing new videos.

Snippets come from rough auto-captions, so results lean on the lecture title + timestamp with the
snippet as supporting context. Search currently includes sibling offerings (not just canonical) —
filter to canonical later if duplicates feel noisy.

## Problem sets & solutions

A `ProblemSet` holds `body` (the problems) and `solution` (worked answers), both Markdown + KaTeX,
authored per `scripts/problem-sets-style.md`. Published sets render at
`/courses/[courseId]/problems/[problemSetId]`.

**Solutions are public by default.** `ProblemSet.solutionsPublic` (default `true`) is the *single*
source of truth for solution visibility — uncheck it in the set's admin editor to withhold a set's
answers. There is deliberately no per-class override: the old `Assignment.solutionsReleased` column
is **dropped** (nothing read it). Two writable switches for one visible outcome meant the admin UI
could disagree with what students actually saw.

**Solutions render inline with the problems they answer**, not as a blob at the bottom.
`lib/problem-sets.ts` splits both halves into *numbered items* (`**1.**`, `**1. (2 pts ••)**`) and
*named sections* (`### Extra Credit`), matching each problem to its answer by number or by heading
(the trailing points tag is normalized away, since the body writes `### Extra Credit (3 pts •••)`
where the solution writes `### Extra Credit`). A heading only opens a section *after* the first
numbered item — before that it's still the document's own title. If the two sides don't line up, it
falls back to rendering solutions as one appended block rather than mis-attaching them; an
*orphaned solution* (no matching problem) forces that fallback so authored work is never dropped.
`components/ProblemSetView.tsx` renders per-problem reveal toggles plus a master "reveal all".

**Admin editor** (`app/admin/problem-sets/ProblemSetEditor.tsx`) opens on **Review**: each problem
beside its solution, one row each, built from `reviewProblemSet()`, which, unlike
`pairProblemSet`, never degrades. It keeps every part and flags orphaned or duplicate numbers. A row
edits in place: `splitAuthored` records each part's source line range, and `replaceChunk` /
`insertChunk` splice the edit back into the full Markdown. "Checked" marks are per device
(localStorage, hashed on the row's text so an edit clears them). Keys: C checks and advances, [ ]
page between sets, ⌘S saves. **Source** (`?mode=source`, old `?mode=edit`) is the raw Markdown;
**Student view** renders `ProblemSetView` with unsaved edits.

**Lecture links.** `ProblemSetVideo` is many-to-many on purpose — a set follows a textbook chapter,
so it usually spans several lectures, and a lecture can be covered by more than one set. Tag them
from the set's admin editor. Lecture pages then show a **Practice** section; set pages show
**Covers** chips.

**Print/PDF.** `/courses/[courseId]/problems/[problemSetId]/print` (add `?solutions=1` for an answer
key) — same `(print)` route-group pattern as the lecture-notes print page, sharing
`components/PrintControls.tsx`.

**Point-tag gotcha:** the two courses use the same glyph differently. Physics encodes the point
value redundantly as bullets (`1 pt •`, `2 pts ••`, `3 pts •••`) with extra credit in a separate
`### Extra Credit` section; Linear Algebra uses bullets to mark extra credit inline. Physics bodies
also repeat the totals in a prose line (`*Core: N points · Extra credit: M points*`), so a set's
totals live in three places (per-problem tags, that prose line, and the `points`/`extraCreditPoints`
columns) — plus `Assignment.points`, which is **copied** from the set at assign time and does NOT
follow later edits (the gradebook divides by the assignment's own value).

## Practice drills (`/drills`)

Procedurally-generated, timed/scored practice — distinct from quizzes (which draw from the stored
`QuizQuestion` bank). A drill generates an endless stream of random problems **client-side**; there
is no question bank and nothing to author for the *procedural* drills. 62 drills ship across seven
categories (see `lib/drills/categories.ts`): Mental Math, Trigonometry, Calculus, Linear Algebra,
Geography, plus two **bundled-bank** grammar categories (see "Grammar drills" below).

- **Framework:** a drill type is pure data + a `generate(level)` function (`lib/drills/types.ts`
  `DrillDef`). One generic client player (`components/drills/DrillPlayer.tsx`) renders and grades any
  drill; the only thing that varies is the answer-input mode — a discriminated union on
  `Problem.input` (`numeric` | `choice` | `fields`). The correct answer lives inside the input
  descriptor, so grading is mechanical.
- **Adding a drill** = write `lib/drills/generators/<name>.ts` exporting a `DrillDef`, then add it to
  `DRILLS` in `lib/drills/registry.ts` **and** to a category's `drillSlugs` in
  `lib/drills/categories.ts` (a drill missing from every category is reachable by URL and search but
  never listed). The `/drills/<slug>` route, mode/level selection, KaTeX, and persistence all work
  automatically. Candidates that map onto existing input modes:
  degree↔radian / log rules / derivative-of-power (`numeric`), truth tables / dot-cross + right-hand
  rule (`choice`/`fields`), factoring (`choice`).
- **Math + diagrams:** KaTeX via `components/drills/Tex.tsx` (a thin `katex.renderToString` wrapper,
  lighter than `MarkdownNotes`). Diagrams are inline SVG (`components/drills/DrillDiagram.tsx`) — no
  image hosting. Unit-circle exact values are matched by a **canonical key, never a float compare**;
  `Math.sin` only positions the diagram.
- **Gamification:** finishing a session calls `recordDrillSession` (`lib/actions.ts`), which writes a
  `DrillAttempt` row and direct-grants drill badges (`drill-first`, `drill-streak-10`,
  `drill-sessions-25`, `drill-flawless-timed`) — same idempotent pattern as the review badges, so
  existing scoring is untouched. `DrillAttempt.completedAt` feeds the 🔥 streak via `getStreak` in
  `lib/gamification/engine.ts`. Drills are fully playable signed-out (no persistence, no toast).
- **Per-course discoverability (no code):** attach a `TOOL` Resource whose `url` is an internal path
  like `/drills/unit-circle` to a relevant course — the existing course Resources section renders it.
- **Migration:** `DrillAttempt` was added in `prisma/migrations/20260628000000_add_drill_attempt/`.
  Apply with `npx prisma migrate deploy && npx prisma generate` from `edu-platform/` (no TTY for
  `migrate dev` here; local + prod share the one DB).

**Hub structure (mirrors iOS `DrillsView`).** With 60+ drills, `/drills` lists **categories**, not
drills: seven rows that click into `/drills/c/<category>`. Above them sit a client-side search
(matches title + blurb + category name, match highlighted) and a "Continue" strip of the 5
most-recently-opened drills. Recents are device-local (`localStorage`, `lib/drills/recents.ts`, read
via `useSyncExternalStore` so SSR and client agree — never via an effect); the ✦ pass state stays
server-derived. The hub is passed **serializable drill metadata only** — `DrillDef`s hold generator
functions and would drag the grammar banks + geo atlas into the client bundle.

**Grammar drills (bundled banks, not procedural).** The `Grammar` (✒️ practice) and
`Grammar Lessons` (Harvey homework) categories are generated from `content/grammar/` at the repo
root by `tools/grammar/build_app_content.py`, which emits byte-identical JSON to **both** apps —
`edu-web/lib/drills/grammar/data/` and `edu-ios/Resources/Grammar/`. Edit the source in
`content/grammar/`, never the generated `data/` files. `lib/drills/grammar/bank.ts` turns a bank
into `DrillDef`s. A lesson is **aced** by a flawless 30-question homework run; that state is derived
server-side from `DrillAttempt` rows (`lib/lessons.ts`) and shared with iOS via
`GET /api/mobile/v1/me/lessons`, so the ✦ is one fact across platforms.

| Route | Purpose |
|---|---|
| `/drills` | Hub — search, a "Continue" strip, and seven category rows |
| `/drills/c/[category]` | One category's drills, listed as rows |
| `/drills/[slug]` | Difficulty + mode picker, then the drill session |

## Community quiz-post scheduler (`scripts/`, local-only)

Schedules a lecture's 10 published quiz questions as **YouTube Community "Quiz" posts, 12h apart**
(a ~5-day engagement funnel, each linking back to the lecture). Unlike the chapters pipeline, this
is **NOT API-backed**: the YouTube Data API v3 has no endpoint for community/quiz posts, so the only
fully-automated path is **browser automation of the youtube.com composer**. This runs **only locally
on Donald's Mac and is never deployed to Vercel** (Playwright is a devDependency).

**Auth (one-time):** `npx tsx scripts/yt-community-auth.ts` opens a persistent Chrome profile
(`.yt-profile/`, gitignored) headed; log into @donaldDtimpson manually once and the session sticks.
Google blocks sign-in from automation-flagged browsers, so `lib/yt-studio.ts` launches Chrome with
`ignoreDefaultArgs:["--enable-automation"]` + `--disable-blink-features=AutomationControlled` (no
`navigator.webdriver`, no infobar) — that's what lets the manual login through.

**Pieces:**
- `lib/community-post.ts` — pure builder. `buildQuizPosts(prisma, youtubeVideoId, {start, intervalHours})`
  reads the 10 published `QuizQuestion` rows and returns posts. The post **caption carries the question
  prompt** (the quiz module only holds the answer choices + an optional explanation) plus a CTA link to
  `/courses/{courseId}/{videoId}`. Schedule times must land on :00/:15/:30/:45 (the picker's increments).
- `lib/yt-studio.ts` — Playwright helpers: persistent-context launch, `need()` (waits for an expected
  element, else screenshots to `scripts/community-debug/` and **aborts** — never blind-clicks), jitter.
- `scripts/post-quiz-community.ts` — the automation.

**Usage:**
```
npx tsx scripts/post-quiz-community.ts --video <youtubeVideoId> [--dry-run] \
    [--start "YYYY-MM-DD HH:mm"] [--interval-hours 12] [--from <n>] [--force]
```
- `--dry-run` composes the first post + sets its schedule, screenshots, and aborts **before
  confirming** (nothing posts). Always dry-run first.
- `--from <n>` (1-based) resumes mid-run without re-posting earlier ones; pin `--start` to keep the
  spacing aligned with already-scheduled posts.
- On success writes a marker `scripts/community-posts/{youtubeVideoId}.json` (idempotent; `--force`
  overrides). Posts are **scheduled**, so review/delete them in YouTube Studio (Content → Posts →
  Scheduled) before they publish.

**Composer flow (reverse-engineered; selectors are fragile):** youtube.com `/channel/{id}/community`
→ masthead **"Create" → "Create post"** (as of 2026-07 the post-type buttons no longer render inline;
they live behind this menu — `openComposer` clicks both) → "Add a quiz" → fill `Answer N` placeholders
(+ "Add answer" for >2) → per-option "Mark as correct
answer" toggle (option 0 correct by default) → optional "Add an explanation (optional)" → type the
caption into the `[contenteditable]` ("What's on your mind?") via `insertText` → "Action menu" →
"Schedule post" → `#date-picker` calendar (click the `.calendar-day` whose text is the day, past days
are disabled; **read `#date-label-text` back to confirm**) → time `option` (e.g. "9:00 AM") → confirm
"Schedule". Each post reloads the page for a clean composer. If YouTube redesigns the composer, the
selectors here are the first thing to re-check.

## End-screen automation (`scripts/yt-endscreens.ts`, local-only)

No Data API for end screens, so this drives YouTube Studio's **video editor** (`/video/{id}/editor` →
End screen row → Edit, or "Add end screens" → Apply template) with the same `.yt-profile/` Chrome as
the quiz-post tool (never run both at once). Standard = Studio's **"1 video, 1 subscribe"** template
with the video set to a *specific* video: the next public lecture in site order, or for a course's last
lecture the first lecture of the next course from the `CourseLink` graph (`lib/endscreen-plan.ts`:
RECOMMENDED → RELATED → most-viewed same-category course that isn't an ancestor).

```bash
npx tsx --env-file=.env scripts/yt-endscreens.ts --plan            # rebuild ../.parity/yt-endscreens/plan.json
npx tsx --env-file=.env scripts/yt-endscreens.ts --video <ytId>    # one video (e.g. after a new upload, redo the previous last lecture too)
npx tsx --env-file=.env scripts/yt-endscreens.ts --all | --retry-failed [--dry-run]
```

- The end screen editor's Save posts only `youtubei/v1/video_editor/edit_video` with `{endscreenEdit}` —
  no title/description — and a `page.route` guard aborts anything else (and blocks `metadata_update`).
- Current state is read from Studio's own `creator/get_creator_endscreens` response; already-standard
  videos are skipped. Picker cards are matched by thumbnail URL (`/vi/<id>/` or `/vi_webp/<id>/`).
- Template element positions: video left 0.0228 / top 0.5245, subscribe left 0.8228 / top 0.549, 20 s.

## Thumbnails (`scripts/thumbs/`, local-only)

Renders the channel's YouTube thumbnails from JSON specs (HTML templates screenshotted by system
Chrome) and uploads them with `thumbnails.set`. Engine: `lib/thumbs/` (spec types, layouts, hook
fitting, validation, ledger, hook placement) and `scripts/thumbs/`. Design:
`docs/superpowers/specs/2026-12-31-thumbnail-system-design.md`. Signature on every layout: crimson
band down the left edge, Archivo Black hook of ≤4 words, course + lecture chip, nothing in the
bottom-right 300×120 (duration stamp).

```bash
npx tsx scripts/thumbs/fetch-videos.ts --videos id,... | --playlists PL...   # titles+descriptions cache (1 unit / 50 ids)
npx tsx scripts/thumbs/check-specs.ts [--batch lyceum|ab|new]                # validate specs, no rendering
npx tsx scripts/thumbs/render.ts --spec <file> | --batch <name> | --fixture   # -> scripts/thumbs/.cache/out/
npx tsx scripts/thumbs/review-page.ts --batch <lyceum|ab> [--manifest-only]  # review page (artifact) + reviewed.json
npx tsx scripts/thumbs/approved-ids.ts review-docs.json > approved.json     # db docs -> --approved ids
npx tsx --env-file=.env scripts/thumbs/upload.ts --batch <lyceum|new> --approved ids.json [--dry-run]
npx tsx scripts/thumbs/new-upload.ts --latest | --video <id> | --captions <id> | --frame <id>  # new uploads
npx tsx scripts/thumbs/studio-ab.ts --video <id> [--arms B.jpg C.jpg] [--live | --readonly]  # Studio A/B test
npx tsx scripts/thumbs/measure.ts --csv <Studio Content export> [--specs lyceum]  # odd/even readout, 6-8 wks after lyceum
scripts/thumbs/.venv/bin/python scripts/thumbs/picker/pick.py <id>           # frame picker (venv: picker/requirements.txt)
```

- **Specs** live in `scripts/thumbs/specs/<batch>/<videoId>[-arm].json` (`lyceum` = the 36-video
  replacement batch, `ab` = A/B arms, `new` = new uploads). Hooks must not repeat the title and must
  cite a chapter start (`hookChapter`; after 10:00 needs `late: true`; `0:00` = main topic). Every
  asset lives under `scripts/thumbs/assets/` with a `sources.json` row (PD/CC0/CC-BY(-SA) with
  credit, or `own`). **No AI-generated imagery**, and no paths into `downloads/` or `.parity/`.
- **Review → approval.** `review-page.ts` re-renders every spec, then writes
  `.cache/review/<batch>/index.html` + `img/` (publish as an artifact with the db capability; answers
  land in collection `review`) and `reviewed.json` (doc id → sha256 of the image shown). Docs are
  `{ choice, note }` keyed `<videoId>` (lyceum) or `<videoId>-B`/`-C` (ab arms). **`choice: "keep"`
  = approved** (buttons "Use new" / "Use in test"); **`"swap"` = redo** (button "Redo"). Export the
  docs as a JSON array of `{ id, choice }` and run `approved-ids.ts` to get `--approved`. `upload.ts
  --batch lyceum` and `studio-ab.ts` require that manifest and refuse any image whose sha256 differs
  from what was reviewed (naming the video): after a spec tweak, rebuild the page and review again.
  `--manifest-only` hashes an already-published page's `img/` without touching it. The `new` batch
  (auto path, no review) is exempt.
- **Ledger:** `scripts/thumbs/ledger.json` (committed) gets one entry per confirmed upload; an
  unchanged image is never re-sent. `upload.ts` caps at **80 uploads per local day** across batches,
  stops on a quota error, refuses real runs before 2027-01-02 and never serves the `ab` batch.
- **Quota** is shared with the rest of the channel tooling (10,000/day): `thumbnails.set` is 50
  units; `channels`/`playlistItems`/`videos.list` are 1 each. Never `search.list`. The cap's day is
  the Mac's local day; the quota itself resets at midnight Pacific.
- **New uploads:** `/current-quiz` step 0 does this first, before anything that needs the video to be
  public (uploads are scheduled ~24 h ahead). `new-upload.ts --latest` checks the 10 newest uploads
  via OAuth (private/scheduled too; 3 units) and lists every one still needing a thumbnail. Status:
  `done` (in the ledger, or public before 2027-01-02 with Donald's hand-made thumbnail), `pending`
  (scheduled, publish time ahead), `overdue` (public or past its publish time with no upload: warn),
  or `skipped` (private/unlisted with no `publishAt`: not scheduled, no thumbnail made). `--captions` fetches the
  auto-captions with the same cookies (none yet → hook the main topic at `0:00`). `--frame` downloads
  the video with cookies exported from `.yt-profile` (yt-dlp's `--cookies-from-browser` hangs on that
  profile's mock keychain), deleted right after (also on Ctrl-C/SIGTERM; a stale file is cleared at
  start; a SIGKILL while `pick.py` runs can still leave it, 0600 and git-ignored, until the next run),
  and picks a frame whose face leaves room for the hook; the spec's `face` box makes the
  classroom template keep the hook clear of it. An existing frame asset is never overwritten
  (`<id>-2.jpg`, ...). "Swap thumbnail" = redo the spec and re-upload.
- **Studio A/B tool** (`studio-ab.ts`): no API exists, so it drives Studio with `.yt-profile`,
  headed, dry-run by default. `--arms` overrides the default `.cache/out/<id>-B.jpg`/`-C.jpg`;
  `--readonly` blocks even the arm uploads (to log what the dialog sends). Run only arms approved
  on the ab review page. A context-wide allow-list guard (`lib/thumbs/studio-guard.ts`) aborts
  every write except the thumbnail upload and, with `--live`, one thumbnail-only experiment for that
  video. Never touches titles, descriptions or visibility. One `.yt-profile` tool at a time: it,
  `new-upload.ts --frame` / `--captions` and the end-screen script refuse while another Chrome holds
  the profile; the community-post scheduler does not check, so don't start anything while it runs.
- **Cleanup:** `scripts/thumbs/.cache/` (videos, frames, renders, models, cookies) and
  `scripts/thumbs/.venv/` are git-ignored; `pick.py` deletes each downloaded video unless
  `--keep-video`. Clear `.cache/video/` and `.cache/frames/` when a batch ships. Keep `.cache/review/` (its `reviewed.json` gates uploads and A/B runs) until that batch is live.
