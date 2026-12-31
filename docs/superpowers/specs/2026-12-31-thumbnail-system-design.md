# YouTube thumbnail system: design

Date: 2026-12-31. Owner: Donald (Timpson Lyceum channel). Research, prototypes and reviews live in the git-ignored `.parity/yt-thumbs2/` (REPORTs, `proto/*`, `review/*`, proposal page https://claude.ai/artifact/Fth64hSpEe5bYeBTRiU19f with Donald's decisions in its `decisions` db collection).

## Intent and why

Thumbnails on the channel were made ad hoc, by hand, in drifting styles (red-border face cut-outs, AI philosophers, AI Roman scenes, and the 2026 marble/parchment "Lyceum" look). Making good ones by hand is tedious, so Donald fell back on a low-effort AI look that may be the wrong look. He wants a **streamlined, evidence-driven process**: thumbnails produced automatically, his hands-on time about a minute per video, and decisions made by testing rather than taste (his or Claude's).

Research found that lecture position and topic dominate performance, that the channel's history cannot tell us how much thumbnail style matters (style is constant within a course), and that only one style is clearly weak: the 2026 Lyceum look (12–25 small words, lowest recent CTR). Hence **test before you rebuild**.

## Goals

1. Replace the 36 Lyceum-style thumbnails (Linear Algebra 2026, University Physics II 2026, Beginning Grammar 2026) now, in a way that also teaches us something (odd/even split between two styles).
2. Run YouTube A/B thumbnail tests on the videos with real current traffic, with genuinely different options, set up automatically.
3. Every new lecture upload gets a thumbnail automatically, with a way for Donald to swap it.
4. One rendering engine and one brand definition that every style uses, so styles look like one channel and are maintainable.
5. After the tests (~5 weeks), roll the winning style(s) out course by course (separate follow-up decision, not part of this build).

## Non-goals (this build)

- Re-thumbnailing the whole catalogue. Physics I, General Topology, History of Philosophy, History of Rome and the old courses keep their current thumbnails except where an A/B test is running.
- A diagram library beyond what the 36 even-lecture concept thumbnails and the test arms need.
- Dynamic Thumbnails (Studio's per-viewer personalisation). It never names a winner, so it teaches nothing; revisit after the tests.
- Re-uploading any video (e.g. Gödel). Never.
- Title tests (possible later; Studio A/B supports titles).

## Anti-goals (failure even if it "works")

- Anything that reads as AI slop. No AI-generated imagery in shipped thumbnails for this build (local Flux stays available for backgrounds later, never for faces or hero images).
- Hooks that promise what the video doesn't deliver.
- Text painted onto Donald's real board that he never wrote. Overlaid text must look clearly typographic.
- Donald pulled into fixing pipeline misses. Claude reviews candidates; Donald sees only finished options.
- Neighbouring lectures that look identical (his "I already watched that" concern) — but variety effort is capped for L3+ lectures.
- Touching anything on YouTube other than thumbnails and A/B experiments (no titles, descriptions, visibility).

## Constraints

- Donald's time: ≤1 min per video typical, 5 min ceiling. Claude's processing time can be long.
- No paid AI services. Local models only.
- YouTube Data API quota: 10,000 units/day shared with other jobs (the nightly description refresh uses ~9,000 until it finishes on the night of Jan 1→2, 2027). `thumbnails.set` costs 50 units. Upload only on days the quota is free, capped (~80/day), with a ledger so retries don't double-upload.
- Studio automation uses the logged-in Playwright profile `edu-web/.yt-profile` (same as `scripts/yt-endscreens.ts`), one process at a time, with a request guard that only lets through the specific mutation being performed.
- Repo is public: no secrets; art must be PD/CC0 (preferred) or CC-BY/BY-SA with attribution recorded; Donald's own frames are fine.
- Disk: lecture video is cached only while picking frames, then deleted; keep chosen frames only.
- Output: 1280×720 JPEG < 2 MB.

## Decisions Donald made (2026-12-31, verbatim intent)

| Item | Decision |
|---|---|
| Lyceum-style replacement | Yes, split: classroom on odd lectures, concept on even. He likes the concept look personally but wants data, not his taste. |
| A/B tests | Yes, Claude sets them up in Studio. Base the video list on current traffic. Don't assume Gödel is dead; re-uploading was floated and is rejected (see non-goals). |
| Photo session | No. Face-arm images come from existing lecture video. |
| Rome | One A/B test on Rome L1 only (agreed 2026-12-31); the rest of Rome stays as is. |
| Hook rule | Hooks are delivered early or are the main topic — **except** a genuinely clever hook may pay off later if the description links that chapter. |
| New uploads | Automatic thumbnail, with a swap link. |

## The A/B test set (by last-90-day impressions)

University Physics I L0, L1, L2, L3, L4, L5 (each ~5.8–8.8K impressions/quarter), Kurt Gödel's Ontological Argument (~5.2K), General Topology L1 "Axiomatic Set Theory" (~2.8K), and History of Rome L1 (current AI art vs real art vs a second real-art option).

Each test has three arms (Studio A/B allows up to 3 thumbnails):
1. **Current** thumbnail (control).
2. **Classroom** (STEM) — or **real art** where the content is a person (Gödel: real 1925 photo + typewriter claim, pending licence verification).
3. **Concept** (STEM) — or **expressive Donald + one real object/word** for entry videos and Gödel, built from the best-expression 1080p frames.

Exact arm per video is the builder's call within that pattern; every arm must differ strongly from the others. YouTube decides the winner on watch time; we accept its verdict. Start tests as soon as the arms are approved; check at 2 and 4 weeks.

## Styles (one engine)

All styles render through **one engine**: an HTML/CSS template per layout, filled from a JSON spec, rendered to 1280×720 by Playwright (system Chrome) with KaTeX and web fonts. Python (or Node) helpers only *prepare layers* (picked frames, cut-outs, art crops). One `brand.css` and one `subjects.json` (fixed subject colour per course) shared by all layouts.

**Shared signature** (must survive 168×94): a crimson band down the left edge with a thin subject-colour inner stripe; one hook typeface (Archivo Black); hero text ≤4 words; course + lecture in a small chip (secondary, allowed to be unreadable at phone size); nothing in the bottom-right corner (duration stamp); no footer bar.

**Classroom** (prototype: `.parity/yt-thumbs2/proto/classroom/`): full real frame of Donald standing/pointing at his board, hook set large in clean type over the least important board region. Frame picker scores face size/sharpness/eyes open/mouth closed, standing posture, pointing arm, board content, preference for the hook's chapter; returns top 12 + contact sheet; Claude chooses (Donald never sees misses). Tone down saturation (prototype greens are neon); prefer expressive faces. Drop the prototype's "write" layout (fake handwriting) and "zoom" (720p softness, headshot sameness) unless 1080p fixes it.

**Concept** (prototype: `proto/concept/`): one correct typeset equation or diagram from the lecture + hook + big coloured lecture number. Increase contrast versus the prototype's dark chalk (reviewers measured it lowest-contrast in the feed); a lighter/parchment variant may be the default. Fallback for any lecture: labelled equation lines (TeX rows) when no diagram type exists.

**Real art** (prototype: `proto/art/`): needed for the Gödel arm and future philosophy/Rome rollouts; keep the finder (Commons/Met/AIC, licence filter, `sources.json`) and the "no same artwork within ±2 lectures" rule. Prefer bright, single-subject images; recognisable portraits for famous figures.

**Grammar** (Beginning Grammar is in the replacement batch): odd lessons = classroom (projector rooms: a real frame where the slide is legible, hook as clean type — not a fake slide), even lessons = concept (sentence diagrams, word-form transformations).

## Hooks

Claude drafts 3–5 hooks per video from the chapter list and transcript, picks the best, and records the supporting chapter timestamp in the spec. Rules: ≤4 words; complements, never repeats, the title; passes a one-second test for someone who never took the course; delivered early or the lecture's main topic, unless clever-and-late with a chapter link in the description — *builder's call (Claude): the video's existing published YouTube chapter list counts as that link; the validator checks the hook's timestamp matches a chapter in `scripts/chapters/{id}.txt`, and late hooks are not allowed on videos without published chapters; no description edits*; witty is welcome, crude is not. A validator checks word count, title overlap, and that a timestamp is present.

## Process

**Replacement batch (36 videos):**
1. Build specs per course (Claude drafts hooks, picks frames/diagrams).
2. Render; Claude reviews at full and phone size; re-pick anything weak.
3. Publish a review page (artifact with Keep / Swap / note per video, db-backed); Donald reviews in one sitting (~36 × ≤20 s).
4. Upload approved thumbnails with the capped, ledgered uploader once the description refresh has finished (from Jan 2, 2027).
5. Record a baseline (Studio export of the 36 videos' CTR for the 90 days before upload) and the odd/even assignment.

**A/B tests:** render arms → Donald approves on the same review page → Studio automation creates each A/B test (Experiments → A/B test, upload 3 thumbnails, start), guarded so only the experiment-creation call goes through; screenshot each result.

**New uploads (Donald, 2026-12-31):** Donald no longer makes thumbnails. He will upload new lectures **scheduled** (not published immediately), roughly 24 hours out; anything up to 24 h after his upload is fine. So there is no placeholder step: the pipeline has the scheduled window to wait for captions, then sets the full thumbnail before the publish time. The pipeline must therefore find the newest lecture even while it is still private/scheduled (the site sync is public-only, so detect it from the YouTube API — the uploads playlist / `videos.list` with `status.publishAt` — not from the site DB), and must warn in its report if the publish time passes with no custom thumbnail set. *Choosing the best release time is a separate follow-up project (Donald raised it: schedule strategically rather than publish when ready) and is not part of this build.*

`/current-quiz` (`edu-web/.claude/commands/current-quiz.md`) gains a step: render the default style for that course (odd/even rule for the three replacement courses; classroom for other STEM; art for philosophy/Rome), upload it, and include the thumbnail plus a swap instruction in its end-of-run report. Swap = Donald says so in chat (or a follow-up review page); keep it that simple.

**Measurement:**
- A/B: YouTube's verdict per video.
- Odd/even (36 videos): compare CTR of classroom vs concept lectures over 6–8 weeks after upload. Pre-registered rule: a style "wins" if its impression-weighted CTR is ≥0.3 pp higher than the other with both having ≥2,000 impressions; otherwise call it a tie and choose on maintainability. The description refresh touched odd and even lectures alike, so it cancels.
- Report results on a page Donald can read; then he decides the rollout.

## Housekeeping

- Move every asset a spec references out of `.parity/yt-thumbs2/downloads/` into a kept assets folder; the build fails if a spec references `downloads/`.
- Delete `.parity/yt-thumbs2/downloads/` (≈20 GB: cached lecture video, art originals, local image model) when this build ships; it is logged in `.parity/STATE.md` and memory so it isn't forgotten.
- Verify the licence of every art image before upload (notably the 1925 Gödel photograph on the channel's second-busiest standalone).

## Left to the builder

- File layout and language split for the engine (keep it in `edu-web/scripts/thumbs/` or similar, committed; caches git-ignored).
- Exact layouts within the signature, colour values per subject, picker weights, diagram set for the 18 even lectures.
- Which of the three arm patterns each A/B video gets, within "strongly different".
- Studio automation details (selectors, waits), following `scripts/yt-endscreens.ts` conventions.
- Uploader scheduling around the quota.
