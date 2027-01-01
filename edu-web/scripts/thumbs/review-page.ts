import fs from "node:fs";
import path from "node:path";
import { reviewDocId, sha256Hex, type ReviewManifest } from "../../lib/thumbs/reviewed";
import type { ThumbSpec } from "../../lib/thumbs/spec";
import { defaultOut, loadVideoCache, renderSpec } from "./render";

// Builds the static review page for a batch: the current YouTube thumbnail beside each
// new render, with an approve / redo choice and a note saved to the artifact db collection `review`.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/review-page.ts --batch <lyceum|ab>
//   npx tsx scripts/thumbs/review-page.ts --batch <lyceum|ab> --manifest-only
//
// Output: scripts/thumbs/.cache/review/<batch>/index.html + img/ + reviewed.json. Every spec is
// re-rendered into scripts/thumbs/.cache/out before it is copied (never a stale render).
// reviewed.json maps each doc id to the sha256 of the exact image shown for that option;
// upload.ts (lyceum) and studio-ab.ts (ab) refuse any image that differs (lib/thumbs/reviewed.ts).
// --manifest-only writes reviewed.json from an existing review folder's img/ files and touches
// nothing else (no render, no HTML, no image changes): for a page that is already published.
//
// Publish with the Artifact tool using
//   capabilities: { db: { rules: [{ path: "review", read: "view", write: "admin" }] } }
// and read the answers back with ArtifactData (collection `review`).
//   lyceum: one doc per video, id <videoId>.   ab: one doc per arm, id <videoId>-B / <videoId>-C.
// Doc shape: { choice: "keep" | "swap", note }.
//   choice "keep" = APPROVE the new render / arm (button "Use new", ab "Use in test");
//   choice "swap" = REDO it (button "Redo"). Approved ids = docs with choice "keep"
//   (approved-ids.ts turns the exported docs into upload.ts's --approved file).

const THUMBS = path.resolve(__dirname);
const REVIEW_DIR = path.join(THUMBS, ".cache", "review");

type Item = {
  videoId: string;
  title: string;
  hook: string;
  /** Review-control doc id and the new image it judges; "lyceum" has one, "ab" has B and C. */
  options: { docId: string; label: string; img: string }[];
  current: string;
};

const esc = (s: string) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

async function downloadCurrent(videoId: string, dest: string): Promise<void> {
  for (const name of ["maxresdefault", "hqdefault"]) {
    const res = await fetch(`https://i.ytimg.com/vi/${videoId}/${name}.jpg`);
    if (res.ok) {
      fs.writeFileSync(dest, Buffer.from(await res.arrayBuffer()));
      return;
    }
  }
  throw new Error(`${videoId}: no current thumbnail on i.ytimg.com`);
}

function pair(src: string, alt: string, cls = ""): string {
  return `<figure class="${cls}"><img class="full" src="${src}" alt="${esc(alt)}" loading="lazy"><img class="phone" src="${src}" alt="${esc(alt)} at phone size" width="168" height="94" loading="lazy"></figure>`;
}

type Batch = "lyceum" | "ab";

/** Page wording per batch. Stored values stay keep/swap; keep = approve, swap = redo. */
const WORDS: Record<Batch, { title: string; keep: string; intro: string }> = {
  lyceum: {
    title: "Replacement Thumbnails",
    keep: "Use new",
    intro: "Under each new thumbnail: <b>Use new</b> approves it (it replaces the current one on YouTube); <b>Redo</b> sends it back to me; add a note saying why.",
  },
  ab: {
    title: "A/B Test Thumbnails",
    keep: "Use in test",
    intro: "Under each new option: <b>Use in test</b> approves it as an A/B arm (YouTube tests it against the current thumbnail); <b>Redo</b> sends it back to me; add a note saying why.",
  },
};

function card(item: Item, batch: Batch): string {
  const options = item.options
    .map(
      (o) => `<div class="opt" data-doc="${esc(o.docId)}">
  <div class="label">${esc(o.label)}</div>
  ${pair(o.img, `${o.label} for ${item.title}`)}
  <div class="controls">
    <button type="button" data-choice="keep">${WORDS[batch].keep}</button>
    <button type="button" data-choice="swap">Redo</button>
    <input type="text" class="note" placeholder="Note" aria-label="Note for ${esc(o.label)}" disabled>
    <span class="saved" aria-live="polite"></span>
  </div>
</div>`,
    )
    .join("\n");
  return `<section class="card">
  <h2>${esc(item.title)}</h2>
  <p class="hook">Hook: <b>${esc(item.hook)}</b> <span class="id">${esc(item.videoId)}</span></p>
  <div class="row">
    <div class="opt"><div class="label">Current</div>${pair(item.current, `Current thumbnail for ${item.title}`)}</div>
    ${options}
  </div>
</section>`;
}

const CSS = `
:root{--bg:#f5ecd8;--card:#fffaf0;--ink:#1a0909;--muted:#6b5a52;--line:#dccfb4;--accent:#6e2020;--on-accent:#f5ecd8;--keep:#2f6b4f;--swap:#a06a00}
@media (prefers-color-scheme:dark){:root:not([data-theme="light"]){--bg:#1a0909;--card:#2a1414;--ink:#f5ecd8;--muted:#b9a99a;--line:#4a2a2a;--accent:#ddb954;--on-accent:#1a0909;--keep:#6fc39a;--swap:#e0a93a}}
:root[data-theme="dark"]{--bg:#1a0909;--card:#2a1414;--ink:#f5ecd8;--muted:#b9a99a;--line:#4a2a2a;--accent:#ddb954;--on-accent:#1a0909;--keep:#6fc39a;--swap:#e0a93a}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.4 system-ui,sans-serif}
main{max-width:1400px;margin:0 auto;padding:16px}
h1{font-size:1.4rem;margin:0 0 4px}
.sub{color:var(--muted);margin:0 0 16px}
#note{padding:8px 12px;border:1px solid var(--line);border-radius:8px;margin-bottom:16px;display:none}
.card{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:16px;margin-bottom:16px}
h2{font-size:1.05rem;margin:0}
.hook{margin:4px 0 12px;color:var(--muted)}.hook b{color:var(--ink)}.id{font-size:.8rem;margin-left:8px}
.row{display:flex;flex-wrap:wrap;gap:16px}
.opt{flex:1 1 320px;min-width:0}
.label{font-size:.8rem;text-transform:uppercase;letter-spacing:.05em;color:var(--muted);margin-bottom:4px}
figure{margin:0;display:flex;gap:8px;align-items:flex-end}
img{border-radius:4px;display:block}
.full{flex:1 1 auto;min-width:0;max-width:100%;height:auto;aspect-ratio:16/9;object-fit:cover}
.phone{flex:0 0 168px;width:168px;height:94px}
.controls{display:flex;flex-wrap:wrap;gap:8px;align-items:center;margin-top:8px}
button{font:inherit;padding:6px 12px;border:1px solid var(--line);border-radius:8px;background:transparent;color:var(--ink);cursor:pointer}
button:disabled{opacity:.5;cursor:default}
button[aria-pressed="true"][data-choice="keep"]{background:var(--keep);color:var(--bg);border-color:var(--keep)}
button[aria-pressed="true"][data-choice="swap"]{background:var(--swap);color:var(--bg);border-color:var(--swap)}
.note{flex:1 1 140px;min-width:0;font:inherit;padding:6px 8px;border:1px solid var(--line);border-radius:8px;background:var(--bg);color:var(--ink)}
.saved{font-size:.8rem;color:var(--muted)}
@media (max-width:520px){.phone{flex-basis:112px;width:112px;height:63px}}
`;

// Runs in the published page. Values from the db are only ever set with textContent/value.
const script = (batch: Batch) => `
(async () => {
  const opts = [...document.querySelectorAll(".opt[data-doc]")];
  let db = null;
  try { db = await window.claude.use("db"); } catch (e) { db = null; }
  if (!db) {
    const n = document.getElementById("note");
    n.textContent = "Saving is not available here, so this page is read-only.";
    n.style.display = "block";
    return;
  }
  const docs = {};
  const paint = (el, d) => {
    el.querySelectorAll("button[data-choice]").forEach((b) => b.setAttribute("aria-pressed", String(!!d && d.choice === b.dataset.choice)));
    const note = el.querySelector(".note");
    if (document.activeElement !== note) note.value = (d && d.note) || "";
  };
  for (const el of opts) {
    const id = el.dataset.doc;
    const ref = db.doc("review/" + id);
    const note = el.querySelector(".note");
    const saved = el.querySelector(".saved");
    const save = async (choice) => {
      docs[id] = { choice, note: note.value };
      saved.textContent = "Saving";
      try { await ref.set(docs[id]); saved.textContent = "Saved"; } catch (e) { saved.textContent = "Not saved"; }
    };
    el.querySelectorAll("button[data-choice]").forEach((b) => { b.disabled = false; b.addEventListener("click", () => { paint(el, { choice: b.dataset.choice, note: note.value }); save(b.dataset.choice); }); });
    note.disabled = false;
    note.addEventListener("change", () => { if (docs[id]) save(docs[id].choice); else saved.textContent = "Pick ${WORDS[batch].keep} or Redo to save the note"; });
    ref.onSnapshot((snap) => { const d = snap.exists ? snap.data() : null; if (d) docs[id] = d; paint(el, d); });
  }
})();
`;

export function buildReviewHtml(batch: Batch, items: Item[]): string {
  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${WORDS[batch].title}</title><style>${CSS}</style></head>
<body><main>
<h1>Thumbnail review: ${esc(batch)}</h1>
<p class="sub">${items.length} videos. Each image is shown full size and at phone size (168 by 94). ${WORDS[batch].intro}</p>
<div id="note" role="status"></div>
${items.map((it) => card(it, batch)).join("\n")}
</main>
<script>${script(batch).replace(/<\/script/g, "<\\/script")}</script>
</body></html>
`;
}

async function main(): Promise<void> {
  const i = process.argv.indexOf("--batch");
  const batch = i >= 0 ? process.argv[i + 1] : undefined;
  if (batch !== "lyceum" && batch !== "ab") throw new Error("usage: review-page.ts --batch <lyceum|ab> [--manifest-only]");

  const specDir = path.join(THUMBS, "specs", batch);
  const specs = fs
    .readdirSync(specDir)
    .filter((f) => f.endsWith(".json"))
    .sort()
    .map((f) => JSON.parse(fs.readFileSync(path.join(specDir, f), "utf8")) as ThumbSpec);
  const outDir = path.join(REVIEW_DIR, batch);
  const manifestPath = path.join(outDir, "reviewed.json");
  const armOf = (spec: ThumbSpec) => {
    const arm = batch === "ab" ? spec.arm : undefined;
    if (batch === "ab" && !arm) throw new Error(`${spec.videoId}: ab spec without arm`);
    return arm;
  };

  if (process.argv.includes("--manifest-only")) {
    // Hash the images already on the (published) page; change nothing else.
    const manifest: ReviewManifest = {};
    for (const spec of specs) {
      const docId = reviewDocId(spec.videoId, armOf(spec));
      const img = path.join(outDir, "img", `${docId}.jpg`);
      if (!fs.existsSync(img)) throw new Error(`${spec.videoId}: ${path.relative(process.cwd(), img)} missing; build the page without --manifest-only`);
      manifest[docId] = sha256Hex(fs.readFileSync(img));
    }
    fs.writeFileSync(manifestPath, JSON.stringify(manifest, null, 2) + "\n");
    console.log(`wrote ${path.relative(process.cwd(), manifestPath)} (${Object.keys(manifest).length} images)`);
    return;
  }

  const videos = loadVideoCache();
  fs.rmSync(outDir, { recursive: true, force: true });
  fs.mkdirSync(path.join(outDir, "img"), { recursive: true });

  const byVideo = new Map<string, ThumbSpec[]>();
  for (const s of specs) byVideo.set(s.videoId, [...(byVideo.get(s.videoId) ?? []), s]);

  const items: Item[] = [];
  const manifest: ReviewManifest = {};
  for (const [videoId, group] of byVideo) {
    const options: Item["options"] = [];
    for (const spec of group) {
      const arm = armOf(spec);
      const docId = reviewDocId(videoId, arm);
      // Always re-render: the page must show what the current spec + templates produce.
      const rendered = defaultOut(spec);
      await renderSpec(spec, rendered);
      const file = `${docId}.jpg`;
      const dest = path.join(outDir, "img", file);
      fs.copyFileSync(rendered, dest);
      manifest[docId] = sha256Hex(fs.readFileSync(dest));
      options.push({ docId, label: arm ? `Arm ${arm}: ${spec.hook}` : `New: ${spec.hook}`, img: `img/${file}` });
    }
    await downloadCurrent(videoId, path.join(outDir, "img", `${videoId}-current.jpg`));
    items.push({
      videoId,
      title: videos[videoId]?.title ?? videoId,
      hook: [...new Set(group.map((s) => s.hook))].join(" / "),
      options,
      current: `img/${videoId}-current.jpg`,
    });
  }

  fs.writeFileSync(path.join(outDir, "index.html"), buildReviewHtml(batch, items));
  fs.writeFileSync(manifestPath, JSON.stringify(manifest, null, 2) + "\n");
  console.log(`wrote ${path.relative(process.cwd(), path.join(outDir, "index.html"))} (${items.length} videos, ${items.reduce((n, it) => n + it.options.length, 0)} controls)`);
}

if (require.main === module) {
  main().catch((e) => {
    console.error((e as Error).message);
    process.exit(1);
  });
}
