# YouTube Thumbnail System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One thumbnail engine that renders classroom, concept, art and face layouts from JSON specs, replaces the 36 Lyceum-style thumbnails (odd = classroom, even = concept), sets up 9 Studio A/B tests, and gives every new scheduled upload a thumbnail automatically.

**Architecture:** Pure logic (spec types, hook validation, layout assignment, upload ledger, Studio guard, odd/even measurement) lives in `edu-web/lib/thumbs/` with vitest tests. Rendering is HTML/CSS templates + one shared `brand.css`, filled from a spec and screenshotted at 1280×720 by Playwright (system Chrome) with KaTeX. Frame picking and face cut-outs are a small Python helper (cv2, rembg, yt-dlp) that writes candidate frames; Claude chooses frames, writes hooks and specs. Uploads use the Data API `thumbnails.set`; A/B tests use the logged-in Studio profile with a request guard.

**Tech Stack:** TypeScript (tsx, vitest, Playwright, KaTeX — all already in edu-web), Python 3 venv (opencv-python-headless<5, rembg, onnxruntime, Pillow, yt-dlp, pytest).

**Spec:** `docs/superpowers/specs/2026-12-31-thumbnail-system-design.md` (read it first). Prototypes to port from (git-ignored, read-only): `.parity/yt-thumbs2/proto/{classroom,concept,art,hook}/`. Research: `.parity/yt-thumbs2/{own,market,review}/`.

## Global Constraints

- Output 1280×720 JPEG < 2 MB.
- Signature on every layout: crimson band down the left edge (`#4a1a1a`, ~28 px) with a thin subject-colour inner stripe (~6 px); hook typeface Archivo Black; hero hook ≤4 words; small course + lecture chip; nothing in the bottom-right 300×120 px (duration stamp); no footer bar.
- Brand colours: crimson-900 `#1a0909`, crimson-700 `#4a1a1a`, crimson-600 `#6e2020`, gold-400 `#cfa135`, gold-300 `#ddb954`, parchment `#f5ecd8`.
- No AI-generated imagery in anything shipped. No text drawn to look handwritten on Donald's board.
- Touch nothing on YouTube except `thumbnails.set` and Studio A/B experiment creation. Never titles, descriptions, visibility. Never re-upload.
- Data API quota is shared (10,000/day); `thumbnails.set` = 50 units; ≤80 uploads/day; no uploads before 2027-01-02 (nightly description refresh runs until the night of Jan 1→2).
- Studio automation: profile `edu-web/.yt-profile` via `launchStudio()` from `lib/yt-studio.ts`; one process at a time; headed; dry-run by default.
- Art: PD/CC0 preferred; CC-BY/BY-SA only with attribution recorded in `sources.json`. Every art asset referenced by a spec must have a `sources.json` entry.
- Repo is public: no secrets, no tokens printed. Caches (`scripts/thumbs/.cache/`, `scripts/thumbs/.venv/`) git-ignored; chosen assets committed under `scripts/thumbs/assets/`.
- No spec may reference a path containing `downloads/` or `.parity/`.
- Hook rules (spec §Hooks): ≤4 words; must not repeat the title; must cite a chapter timestamp from `scripts/chapters/{videoId}.txt`; a hook whose chapter starts after 600 s must be marked `late: true`.

## Review Focus

1. A video with no `scripts/chapters/{id}.txt` → `validateSpec` returns a readable error ("no published chapters"), never throws; the fix is to generate chapters first (the existing chapters pipeline), not to bypass the rule — Task 1 test `validateSpec reports missing chapters`.
2. A hook too long for its layout box → renderer shrinks font down to a floor, then fails loudly with the video id instead of clipping — Task 2 test `render fails on overflow`.
3. Upload run interrupted or hits `403 quotaExceeded` → stop immediately, ledger holds only confirmed successes, re-run skips them — Task 6 tests `planUploads skips same sha` and `upload stops on quota error`.
4. Studio UI changed / expected element missing → screenshot + abort before pressing Start; any non-allowed mutation request aborted — Task 7 test `guard blocks metadata_update`.
5. Scheduled video's publish time passes with no thumbnail in the ledger → `/current-quiz` report shows a warning — Task 8 test `thumbnailStatus flags overdue`.

---

### Task 1: Core types, subjects, layout assignment and hook validator

**Files:**
- Create: `edu-web/lib/thumbs/spec.ts`, `edu-web/lib/thumbs/subjects.ts`, `edu-web/lib/thumbs/assign.ts`, `edu-web/lib/thumbs/chapters.ts`
- Test: `edu-web/tests/thumbs-spec.test.ts`

**Interfaces:**
- Produces:
  - `type CourseKey = "phys1"|"phys2"|"linalg"|"grammar"|"topology"|"calc1"|"discrete"|"logic"|"computation"|"realanalysis"|"geometry"|"algebra"|"philosophy"|"rome"|"standalone"`
  - `type Layout = "classroom"|"concept"|"art"|"face"`
  - `type ThumbSpec = { videoId: string; course: CourseKey; lecture: number|null; layout: Layout; hook: string; hookChapter: string /* "m:ss" or "h:mm:ss" */; late?: boolean; frame?: string; cutout?: string; diagram?: { type: string; params?: Record<string, unknown> }; tex?: string[]; art?: string; artFocus?: [number, number] /* 0–1 x,y */; caption?: string; batch: "lyceum"|"ab"|"new"; arm?: "B"|"C" }`
  - `SUBJECTS: Record<CourseKey, { chip: string; color: string }>` (chip text e.g. `"PHYSICS II"`; one fixed colour per course)
  - `courseKeyFor(courseTitle: string): CourseKey | null` (maps DB/YouTube course titles such as `"University Physics II (2026) – Electricity & Magnetism"`, `"Linear Algebra (2026)"`, `"Beginning Grammar (2026)"`, `"History of Rome – Titus Livius (2025)"`)
  - `defaultLayout(course: CourseKey, lecture: number|null): Layout` — `phys2|linalg|grammar`: odd → `"classroom"`, even (incl. 0) → `"concept"`; other STEM keys → `"classroom"`; `philosophy|rome` → `"art"`; `standalone` → `"face"`.
  - `parseChapters(text: string): { t: number; label: string }[]` (format of `scripts/chapters/*.txt`: lines `m:ss Label` / `h:mm:ss Label`)
  - `validateSpec(spec: ThumbSpec, ctx: { title: string; chapters: { t: number; label: string }[] | null; assetExists: (p: string) => boolean }): string[]` (empty = valid)

- [ ] **Step 1: Write the failing tests** in `tests/thumbs-spec.test.ts`:
  - `defaultLayout`: `("phys2",9)→"classroom"`, `("phys2",8)→"concept"`, `("linalg",0)→"concept"`, `("grammar",11)→"classroom"`, `("topology",11)→"classroom"`, `("rome",13)→"art"`, `("standalone",null)→"face"`.
  - `courseKeyFor("University Physics II (2026) – Electricity & Magnetism")==="phys2"`, `courseKeyFor("Beginning Grammar (2026)")==="grammar"`, unknown → `null`.
  - `parseChapters("0:00 Intro\n12:30 Galileo\n1:24:00 Hausdorff")` → `[{t:0,…},{t:750,…},{t:5040,…}]`.
  - `validateSpec` errors (each its own test): 5-word hook → contains `"hook has 5 words (max 4)"`; hook `"Determinants"` on title `"Determinants and their Properties – Lecture 9"` → `"hook repeats the title"`; `hookChapter:"9:99"` not matching any chapter start → `"hookChapter 9:99 is not a chapter start"`; chapter at 5040 s without `late` → `"chapter starts after 10:00; mark late: true"`; `chapters:null` → `"no published chapters"` (`validateSpec reports missing chapters`); `frame:"…/downloads/x.jpg"` → `"asset path must not reference downloads/ or .parity/"`; layout `classroom` without `frame` → `"classroom layout needs frame"`; layout `art` without `art` → `"art layout needs art"`; layout `concept` without `diagram` and without `tex` → `"concept layout needs diagram or tex"`.
  - A valid spec returns `[]`.
- [ ] **Step 2: Run** `cd edu-web && npx vitest run tests/thumbs-spec.test.ts` — expect FAIL (modules missing).
- [ ] **Step 3: Implement** the four modules. Title-repeat check: lowercase, strip punctuation and stop-words (`the, a, an, of, and, &, to, in, on, for`), error if every remaining hook word appears in the title. Chapter match: exact second match against parsed starts.
- [ ] **Step 4: Run** the same command — expect PASS.
- [ ] **Step 5: Commit** `git add lib/thumbs tests/thumbs-spec.test.ts && git commit -m "thumbs: spec types, subjects, layout assignment, hook validator"`

### Task 2: Render engine (templates, brand, Playwright renderer)

**Files:**
- Create: `edu-web/scripts/thumbs/templates/brand.css`, `.../templates/classroom.html`, `.../templates/concept.html`, `.../templates/art.html`, `.../templates/face.html`, `edu-web/scripts/thumbs/render.ts`, `edu-web/lib/thumbs/fit.ts`, `edu-web/scripts/thumbs/fonts/` (Archivo Black, Inter, Source Serif 4 — OFL, copy from `.parity/yt-thumbs/fonts/`)
- Modify: `edu-web/.gitignore` (add `/scripts/thumbs/.cache/`, `/scripts/thumbs/.venv/`)
- Test: `edu-web/tests/thumbs-fit.test.ts`, smoke render via `scripts/thumbs/render.ts --fixture`

**Interfaces:**
- Consumes: `ThumbSpec`, `SUBJECTS` (Task 1); `diagramSvg` (Task 3) for concept — until Task 3 lands, concept renders `tex` rows only.
- Produces:
  - `fitFontSize(words: string, box: { w: number; h: number }, opts: { max: number; min: number; measure: (text: string, px: number) => { w: number; h: number } }): number | null` (largest size that fits on ≤3 lines; `null` if not even `min` fits)
  - CLI `npx tsx scripts/thumbs/render.ts --spec <path.json> [--out <file.jpg>]` and `--batch <lyceum|ab|new>` (renders every spec in `scripts/thumbs/specs/<batch>/`), default out `scripts/thumbs/.cache/out/<videoId>[-<arm>].jpg`; exits non-zero naming the video if `validateSpec` fails or the hook doesn't fit (`render fails on overflow`).
  - `renderSpec(spec: ThumbSpec, outPath: string): Promise<void>` exported from `scripts/thumbs/render.ts` for reuse.

- [ ] **Step 1: Write failing tests** for `fitFontSize` with a fake `measure` (`w = px*0.6*chars`, `h = px*1.1*lines`): short hook gets `max`; long hook gets a value between `min` and `max`; impossible hook returns `null`.
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-fit.test.ts` — FAIL.
- [ ] **Step 3: Implement `fitFontSize`**, then templates and `render.ts`. Layouts (port the look from the prototypes, adjusted per spec): classroom = full-bleed frame with saturation reduced (CSS `filter: saturate(.8)`), hook in a clean type block over the least-busy side; concept = parchment-light default (higher contrast than prototype chalk), diagram/TeX hero, big lecture number in subject colour; art = full-bleed or bust-on-crimson with hook; face = cut-out of Donald + one object/word. All include the left band + stripe + chip from `brand.css`. In the page, measure real text with `canvas.measureText` and pass to `fitFontSize`; throw on `null`. Screenshot at device scale 1, save JPEG quality 85; assert size < 2 MB.
- [ ] **Step 4: Run** tests — PASS. Then `npx tsx scripts/thumbs/render.ts --fixture` (renders one built-in fixture per layout using assets copied in Task 4, or a solid placeholder image if Task 4 not yet done) — expect 4 JPEGs 1280×720 in `.cache/out/`; open and check the band, stripe, chip and empty bottom-right corner. Also render a fixture with hook `"∀∃ ≠ ∃∀"` and `"n³ beats n!"` to confirm glyphs render (no tofu).
- [ ] **Step 5: Commit** `git commit -m "thumbs: one render engine with shared brand and four layouts"`

### Task 3: Concept diagrams and TeX fallback

**Files:**
- Create: `edu-web/lib/thumbs/diagrams.ts`
- Test: `edu-web/tests/thumbs-diagrams.test.ts`

**Interfaces:**
- Produces: `diagramSvg(type: string, params?: Record<string, unknown>): string` (throws `Unknown diagram type: X`), `DIAGRAM_TYPES: string[]`, `texRows(rows: string[]): string` (KaTeX-rendered HTML).
- Port from `.parity/yt-thumbs2/proto/concept/gen/diagrams.mjs` only the types the batch needs (decided in Task 5; at minimum `limit-points`, `determinant-area`, `potential-well`, `charge-in-B`, `odd-squares`, `sentence-diagram`, `word-forms`, `vectors-sum`) and add new ones as Task 5 requires.

- [ ] **Step 1: Failing tests:** each type in `DIAGRAM_TYPES` returns a string starting with `<svg` containing `viewBox`; unknown type throws; `texRows(["x^2"])` contains `katex`.
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-diagrams.test.ts` — FAIL.
- [ ] **Step 3: Implement** by porting; keep the prototype's computed geometry (values must be mathematically correct, e.g. det [[3,1],[1,2]] = 5).
- [ ] **Step 4: Run** — PASS; render one concept fixture per type and eyeball at 168×94.
- [ ] **Step 5: Commit** `git commit -m "thumbs: concept diagram library and TeX fallback"`

### Task 4: Frame picker, cut-outs and the kept-assets folder

**Files:**
- Create: `edu-web/scripts/thumbs/picker/pick.py`, `.../picker/cutout.py`, `.../picker/requirements.txt`, `.../picker/test_pick.py`, `edu-web/scripts/thumbs/assets/sources.json`, `edu-web/scripts/thumbs/assets/README.md` (one paragraph: what lives here, licence rule)
- Test: `edu-web/scripts/thumbs/picker/test_pick.py`, `edu-web/tests/thumbs-assets.test.ts`

**Interfaces:**
- Produces:
  - `python pick.py <videoId> [--chapter m:ss ...] [--keep-video]` → downloads 1080p (`yt-dlp -f 137 --http-chunk-size 5M` from the venv) to `scripts/thumbs/.cache/video/<id>.mp4`, samples every 2 s, scores (face size, sharpness, eyes open, mouth closed, standing, pointing, board content, chapter preference — port weights from `.parity/yt-thumbs2/proto/classroom/picker.py`), refines ±1.5 s, writes `scripts/thumbs/.cache/frames/<id>/cand_NN.jpg`, `candidates.json` (`[{file, t, score}]`) and `contact.jpg`; deletes the mp4 unless `--keep-video`; exits 2 with a message if the download fails.
  - `select_top(scored: list[tuple[float, float]], n: int, min_gap_s: float) -> list[tuple[float, float]]` in `pick.py` (pure; `(t, score)` pairs, highest scores with ≥ `min_gap_s` between chosen times).
  - `python cutout.py <frame.jpg> <out.png>` (rembg; PNG with alpha).
  - `sources.json`: `{ "<asset relative path>": { "source": url, "licence": "PD"|"CC0"|"CC-BY-4.0"|"CC-BY-SA-4.0"|"own", "credit"?: string } }` — Donald's frames use `"own"`.
- Setup: `cd edu-web/scripts/thumbs && python3 -m venv .venv && .venv/bin/pip install -r picker/requirements.txt`.

- [ ] **Step 1: Failing tests:** `test_pick.py::test_select_top_respects_gap` (`[(0,.9),(1,.8),(10,.7)]`, n=2, gap=5 → `[(0,.9),(10,.7)]`); `test_select_top_n_larger_than_input`. `tests/thumbs-assets.test.ts`: every file under `scripts/thumbs/assets/` (except `sources.json`, `README.md`) has a `sources.json` entry with an allowed licence; `CC-BY*` entries have `credit`.
- [ ] **Step 2: Run** `.venv/bin/pytest picker -q` and `npx vitest run tests/thumbs-assets.test.ts` — FAIL.
- [ ] **Step 3: Implement** `pick.py`, `cutout.py`; copy the prototype assets that Task 5 will reuse (art for Gödel and Rome L1 from `.parity/yt-thumbs2/proto/art/` and `proto/hook/assets/`, with their `sources.json` rows) into `scripts/thumbs/assets/art/`; verify each licence on its source page (the 1925 Gödel photograph especially — drop it if PD status can't be confirmed).
- [ ] **Step 4: Run** both test commands — PASS. Run `pick.py 3DeiRzCSscc --chapter 0:00` end to end and confirm `contact.jpg` exists and the mp4 is gone.
- [ ] **Step 5: Commit** `git commit -m "thumbs: frame picker, cut-outs, licensed asset folder"`

### Task 5: Specs for the 36 replacements and the 9 A/B tests

**Files:**
- Create: `edu-web/scripts/thumbs/specs/lyceum/<videoId>.json` (36), `edu-web/scripts/thumbs/specs/ab/<videoId>-B.json` and `-C.json` (18), `edu-web/scripts/thumbs/assets/frames/<videoId>.jpg` and `assets/cutouts/*.png` as chosen, `edu-web/scripts/thumbs/check-specs.ts`
- Test: `npx tsx scripts/thumbs/check-specs.ts` (validates every spec with `validateSpec` against the video's title from `getVideoSnippet` cache and `scripts/chapters/`)

**Interfaces:**
- Consumes: Tasks 1–4.
- Produces: `check-specs.ts --batch <name>` → prints one line per error, exits 1 if any.

Content work (Claude does it; Donald is not involved until the review page):
- Video lists: replacement = every public video in courses `Linear Algebra (2026)`, `University Physics II (2026) – Electricity & Magnetism`, `Beginning Grammar (2026)` (36 at time of writing; take the list from `.parity/yt-refresh/drafts.json` or `videos.list`). A/B = Physics I L0 `L1Cdz0pCc84`, L1 `XQolZDm7tTQ`, L2–L5 (look up ids by title in drafts.json), Gödel `kYOTmvuiCmE`, General Topology L1 `vgEHIxdn980`, Rome L1 `_zTWml5poRg`.
- Layout per replacement video = `defaultLayout(course, lecture)`.
- A/B arms per spec §A/B: B = classroom (STEM) or real art (Gödel, Rome L1); C = concept (STEM mid-course L2–L5) or face (L0, L1, Gödel, Topology L1). Arm A is the current thumbnail (nothing to render).
- For each classroom/face spec: run `pick.py` with the hook's chapter, choose from the top 12 (expressive face, mouth closed, standing), copy the chosen frame into `assets/frames/` (JPEG q85, ~1920 wide) with a `"own"` row in `sources.json`.
- Hooks per spec §Hooks (3–5 drafted, best kept; cite chapter).

- [ ] **Step 1:** Write `check-specs.ts`; run it on the empty folders — prints "0 specs", exits 0.
- [ ] **Step 2:** Author the 36 lyceum specs; run `check-specs.ts --batch lyceum` until it exits 0.
- [ ] **Step 3:** Author the 18 A/B specs; run `check-specs.ts --batch ab` until it exits 0.
- [ ] **Step 4:** `render.ts --batch lyceum` and `--batch ab`; Claude views every render at full size and at 168×94 next to its neighbours; re-pick frames / rewrite hooks for anything weak; re-render.
- [ ] **Step 5: Commit** specs and assets: `git commit -m "thumbs: specs for Lyceum replacements and A/B arms"`

### Task 6: Review page, upload ledger and uploader

**Files:**
- Create: `edu-web/lib/thumbs/ledger.ts`, `edu-web/scripts/thumbs/review-page.ts`, `edu-web/scripts/thumbs/upload.ts`, `edu-web/scripts/thumbs/ledger.json` (committed, starts `[]`)
- Test: `edu-web/tests/thumbs-ledger.test.ts`

**Interfaces:**
- Produces:
  - `type LedgerEntry = { videoId: string; sha256: string; layout: Layout; batch: string; uploadedAt: string }`
  - `planUploads(rendered: { videoId: string; file: string; sha256: string }[], approved: Set<string>, ledger: LedgerEntry[], cap: number): { videoId: string; file: string; sha256: string }[]` — only approved ids, skips an id whose latest ledger sha equals the rendered sha, at most `cap`.
  - `isQuotaError(status: number, body: string): boolean` (403 with `quotaExceeded` or `dailyLimitExceeded`).
  - `review-page.ts --batch <name>` → writes `scripts/thumbs/.cache/review/<name>/index.html` + `img/` (current thumbnail from `i.ytimg.com` beside each new render, Keep / Swap / note per video saved to the artifact db collection `review`, docs keyed by videoId: `{ choice: "keep"|"swap", note }`). Claude publishes it with the Artifact tool (`capabilities: {db: {rules:[{path:"review",read:"view",write:"admin"}]}}`) and reads answers back with ArtifactData.
  - `upload.ts --batch <name> --approved <ids.json> [--cap 80] [--dry-run]` → `POST https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=…` (body = JPEG, `Content-Type: image/jpeg`, token from `getAccessToken()`), appends a ledger entry after each confirmed 200, stops the whole run on a quota error, refuses to run before 2027-01-02.
- [ ] **Step 1: Failing tests:** `planUploads skips same sha`; re-rendered (new sha) is included; unapproved excluded; `cap` respected; `isQuotaError(403, '{"error":{"errors":[{"reason":"quotaExceeded"}]}}') === true`, `isQuotaError(500, "")===false`; `upload stops on quota error` (inject a fake `fetch` returning 403 quotaExceeded on the 2nd call; ledger has exactly 1 entry).
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-ledger.test.ts` — FAIL.
- [ ] **Step 3: Implement** (make the upload loop a function `runUploads(items, deps: { fetch, now, appendLedger })` so the test can inject).
- [ ] **Step 4: Run** — PASS. `upload.ts --batch lyceum --dry-run` lists 36 items and the units (1,800).
- [ ] **Step 5: Commit** `git commit -m "thumbs: review page, ledgered capped uploader"`

### Task 7: Studio A/B automation

**Files:**
- Create: `edu-web/lib/thumbs/studio-guard.ts`, `edu-web/scripts/thumbs/studio-ab.ts`
- Test: `edu-web/tests/thumbs-guard.test.ts`

**Interfaces:**
- Produces:
  - `isAllowedRequest(url: string, method: string, mode: "readonly"|"create-ab"): boolean` — GETs always allowed; in `readonly` every POST to `youtubei/v1/` that mutates (`video_manager/metadata_update`, `video_editor/edit_video`, `creator/update`, `upload`, anything matching `/experiment|thumbnail/i`) is blocked; in `create-ab` additionally allow only the experiment-creation and thumbnail-upload requests the A/B dialog makes (discover their exact URLs in Step 3's dry run and pin them as literal patterns).
  - `studio-ab.ts --video <id> --arms <B.jpg> <C.jpg> [--live]` — opens `https://studio.youtube.com/video/<id>/edit` → Experiments → A/B test, uploads current + 2 arms (current = download of today's thumbnail if Studio requires a file), sets thumbnail-only, screenshots the filled dialog into `scripts/thumbs/.cache/studio/`, and presses Start only with `--live`. Any missing element → `dumpDebug` + exit 1.
- [ ] **Step 1: Failing tests:** `guard blocks metadata_update` in both modes; `readonly` blocks a POST containing `experiment`; GET of anything allowed; `create-ab` allows the pinned patterns and still blocks `metadata_update`.
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-guard.test.ts` — FAIL.
- [ ] **Step 3: Implement**; first run without `--live` on `L1Cdz0pCc84` in `readonly` mode logging every request the dialog makes; pin the creation endpoints; re-run dry.
- [ ] **Step 4: Run** tests — PASS; dry run on two videos produces screenshots of correctly filled dialogs (Claude checks them).
- [ ] **Step 5: Commit** `git commit -m "thumbs: guarded Studio A/B test automation"`

### Task 8: New scheduled uploads in /current-quiz

**Files:**
- Create: `edu-web/lib/thumbs/new-upload.ts`, `edu-web/scripts/thumbs/new-upload.ts`
- Modify: `edu-web/.claude/commands/current-quiz.md` (add the thumbnail step), `edu-web/CLAUDE.md` (short "Thumbnails (`scripts/thumbs/`)" section: commands, ledger, rules)
- Test: `edu-web/tests/thumbs-new-upload.test.ts`

**Interfaces:**
- Consumes: `defaultLayout`, `courseKeyFor`, ledger.
- Produces:
  - `thumbnailStatus(v: { videoId: string; privacy: "private"|"unlisted"|"public"; publishAt?: string }, ledger: LedgerEntry[], now: Date): "done"|"pending"|"overdue"` — `done` if any ledger entry for the id; `overdue` if no entry and (public, or `publishAt` ≤ now); else `pending`.
  - `scripts/thumbs/new-upload.ts --latest` → finds the newest video in the channel uploads playlist (`channels.list?mine=true` → uploads playlist → `playlistItems.list` → `videos.list part=status,snippet` for `privacyStatus`/`publishAt`; works for private/scheduled videos, unlike the public-only site sync), prints `{ videoId, title, course, lecture, layout, status }` as JSON for the command to use.
- `/current-quiz` step (after chapters exist): run `new-upload.ts --latest`; if `pending`: `pick.py` (classroom/face) or choose a diagram (concept) or art; write `specs/new/<id>.json`; `check-specs.ts --batch new`; `render.ts --spec …`; `upload.ts --batch new --approved [id]` (approval implicit — Donald's decision: automatic); include the thumbnail path and "say 'swap thumbnail' to change it" in the end-of-run report. If `overdue`: put a warning at the top of the report.
- [ ] **Step 1: Failing tests:** `thumbnailStatus flags overdue` (private, publishAt 1 h ago, no ledger → `overdue`); scheduled future → `pending`; ledger entry → `done`; public without entry → `overdue`.
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-new-upload.test.ts` — FAIL.
- [ ] **Step 3: Implement**; edit the command and CLAUDE.md.
- [ ] **Step 4: Run** tests — PASS; `new-upload.ts --latest` against the live channel prints the newest video with a status.
- [ ] **Step 5: Commit** `git commit -m "thumbs: auto thumbnails for scheduled uploads in /current-quiz"`

### Task 9: Odd/even measurement helper

**Files:**
- Create: `edu-web/lib/thumbs/measure.ts`, `edu-web/scripts/thumbs/measure.ts`
- Test: `edu-web/tests/thumbs-measure.test.ts`

**Interfaces:**
- Produces: `compareOddEven(rows: { videoId: string; impressions: number; ctr: number /* percent */ }[], layoutOf: (id: string) => Layout | undefined): { classroom: { impressions: number; ctr: number }; concept: { impressions: number; ctr: number }; verdict: "classroom"|"concept"|"tie" }` — impression-weighted CTR per arm; winner only if ≥0.3 pp ahead AND both arms ≥2,000 impressions, else `"tie"`. CLI `measure.ts --csv <Studio Advanced-mode export>` uses the ledger for `layoutOf` and prints the result (run 6–8 weeks after upload; not now).
- [ ] **Step 1: Failing tests:** classroom 3,000 impr @3.0% vs concept 3,000 @2.6% → `"classroom"`; 0.2 pp gap → `"tie"`; 1,500 impressions on one arm → `"tie"`.
- [ ] **Step 2: Run** `npx vitest run tests/thumbs-measure.test.ts` — FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** `git commit -m "thumbs: odd/even measurement helper"`

### Task 10: Ship the first batches and clean up

**Files:**
- Modify: `.parity/STATE.md` (log), memory `project_thumbnail_research.md`

- [ ] **Step 1:** `review-page.ts --batch lyceum` and `--batch ab`; publish with the Artifact tool; tell Donald; wait for his Keep/Swap; redo swaps (Task 5 Step 4 loop) and republish until all are Keep.
- [ ] **Step 2 (on/after 2027-01-02, after the nightly refresh has finished — check `.parity/yt-refresh/push.log` shows "All done"):** `upload.ts --batch lyceum --approved …` (36 × 50 = 1,800 units). Verify on 3 videos via `i.ytimg.com/vi/<id>/maxresdefault.jpg` that the new thumbnail is live.
- [ ] **Step 3:** `studio-ab.ts --video <id> --arms … --live` for each of the 9 A/B videos; screenshot each started test; list them for Donald with the check dates (+2 and +4 weeks).
- [ ] **Step 4:** Delete `.parity/yt-thumbs2/downloads/` (≈20 GB) after confirming no committed spec references it (`grep -r "downloads/" edu-web/scripts/thumbs/specs` is empty); log in STATE.md; update memory (cleanup done, tests running, measure date).
- [ ] **Step 5: Commit** any remaining repo changes and push.
