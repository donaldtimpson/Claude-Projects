import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { DIAGRAM_TYPES, diagramSvg, texRows } from "../../lib/thumbs/diagrams";
import { chromium, type Browser, type Page } from "playwright";
import type { ThumbSpec } from "../../lib/thumbs/spec";
import { SUBJECTS } from "../../lib/thumbs/subjects";
import { validateSpec } from "../../lib/thumbs/assign";
import { parseChapters, type Chapter } from "../../lib/thumbs/chapters";
import { fitHook } from "../../lib/thumbs/fit";
import { zoneViolations } from "../../lib/thumbs/zone";
import { clearOfFace, faceToCanvas, HOOK_CANDIDATES } from "../../lib/thumbs/hookbox";

// Renders a ThumbSpec to a 1280x720 JPEG: fills the layout's HTML template,
// fits the hook with real font metrics (canvas.measureText -> fitHook), checks
// the signature rules in the page, and screenshots with system Chrome.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/render.ts --spec <path.json> [--out <file.jpg>]
//   npx tsx scripts/thumbs/render.ts --batch <lyceum|ab|new>
//   npx tsx scripts/thumbs/render.ts --fixture      # built-in samples, no validation
//
// --spec/--batch validate each spec first (validateSpec) against the title and
// description cached in scripts/thumbs/.cache/videos.json. Default output:
// scripts/thumbs/.cache/out/<videoId>[-<arm>].jpg.

const EDU_WEB = path.resolve(__dirname, "../..");
const THUMBS = path.join(EDU_WEB, "scripts", "thumbs");
const CACHE = path.join(THUMBS, ".cache");
const OUT_DIR = path.join(CACHE, "out");
const BUILD_DIR = path.join(CACHE, "build");
const TEMPLATES = path.join(THUMBS, "templates");
const KATEX_CSS = require.resolve("katex/dist/katex.min.css");

const MAX_BYTES = 2 * 1024 * 1024;
const JPEG_QUALITY = 85;
/** Hook size range in px at 1280 wide. 76px is ~10px at the 168x94 feed size. */
const HOOK_PX = { max: 170, min: 76 };

const fileUrl = (p: string) => pathToFileURL(p).href;
const shown = (p: string) => (p.startsWith(EDU_WEB + path.sep) ? path.relative(EDU_WEB, p) : p);
const asset = (p: string) => fileUrl(path.resolve(EDU_WEB, p));

function esc(s: string): string {
  return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

// ------------------------------------------------------------------ colour
function rgb(hex: string): [number, number, number] {
  const n = parseInt(hex.slice(1), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}
function luminance(hex: string): number {
  const [r, g, b] = rgb(hex).map((v) => {
    const c = v / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}
function contrast(a: string, b: string): number {
  const [x, y] = [luminance(a), luminance(b)].sort((p, q) => q - p);
  return (x + 0.05) / (y + 0.05);
}
function mix(a: string, b: string, t: number): string {
  const [p, q] = [rgb(a), rgb(b)];
  return "#" + p.map((v, i) => Math.round(v + (q[i] - v) * t).toString(16).padStart(2, "0")).join("");
}
/** The subject colour, darkened toward crimson-900 until it reads on parchment. */
function inkOnParchment(color: string): string {
  for (let t = 0; t <= 1; t += 0.05) {
    const c = mix(color, "#1a0909", t);
    if (contrast(c, "#f5ecd8") >= 4) return c;
  }
  return "#1a0909";
}

// ------------------------------------------------------------------ page building
function head(spec: ThumbSpec): string {
  const color = SUBJECTS[spec.course].color;
  const onSubject = luminance(color) > 0.3 ? "#1a0909" : "#f5ecd8";
  return [
    `<meta charset="utf-8">`,
    `<link rel="stylesheet" href="${fileUrl(KATEX_CSS)}">`,
    `<link rel="stylesheet" href="${fileUrl(path.join(TEMPLATES, "brand.css"))}">`,
    `<style>:root{--subject:${color};--on-subject:${onSubject};--subject-ink:${inkOnParchment(color)}}</style>`,
  ].join("\n");
}

function chrome(spec: ThumbSpec): string {
  const lec = spec.lecture === null ? "" : `<div class="l">L${spec.lecture}</div>`;
  return `<div class="band"></div><div class="chip" data-ink><div class="c">${esc(SUBJECTS[spec.course].chip)}</div>${lec}</div>`;
}

const kicker = (spec: ThumbSpec) => (spec.caption ? `<div class="kicker" data-ink>${esc(spec.caption)}</div>` : "");

/**
 * The concept layout's hero. A spec with `diagram` gets that SVG as the hero, with
 * any `tex` rows beside it (`side`); a spec with only `tex` gets the rows as the hero.
 */
export function conceptHeroHtml(spec: ThumbSpec): { hero: string; side: string } {
  const hasTex = !!spec.tex && spec.tex.length > 0;
  if (spec.diagram) {
    return { hero: diagramSvg(spec.diagram.type, spec.diagram.params ?? {}), side: hasTex ? texRows(spec.tex!) : "" };
  }
  if (hasTex) return { hero: texRows(spec.tex!), side: "" };
  throw new Error(`${spec.videoId}: concept layout needs diagram or tex`);
}

function layoutVars(spec: ThumbSpec): Record<string, string> {
  switch (spec.layout) {
    case "classroom": {
      const cands = clearOfFace(HOOK_CANDIDATES, spec.face ? faceToCanvas(spec.face) : null);
      if (cands.length === 0) throw new Error(`${spec.videoId}: the hook cannot clear the face on this frame`);
      return { frame: asset(spec.frame!), cands: JSON.stringify(cands) };
    }
    case "concept": {
      const hasNum = spec.lecture !== null;
      return {
        number: hasNum ? `<div class="num" data-ink><div class="lab">LECTURE</div><div class="v">${spec.lecture}</div></div>` : "",
        hookW: String(hasNum ? 780 : 1100),
        ...conceptHeroHtml(spec),
      };
    }
    case "art":
      return { art: asset(spec.art!), focus: JSON.stringify(spec.artFocus ?? [0.5, 0.4]), kicker: kicker(spec) };
    case "face":
      return { cutout: asset(spec.cutout!), kicker: kicker(spec) };
  }
}

export function buildPage(spec: ThumbSpec): string {
  const tpl = fs.readFileSync(path.join(TEMPLATES, `${spec.layout}.html`), "utf8");
  const vars: Record<string, string> = { head: head(spec), chrome: chrome(spec), ...layoutVars(spec) };
  return tpl.replace(/\{\{(\w+)\}\}/g, (_, k: string) => {
    if (!(k in vars)) throw new Error(`template ${spec.layout}.html: no value for {{${k}}}`);
    return vars[k];
  });
}

// ------------------------------------------------------------------ rendering
export async function launch(): Promise<Browser> {
  // File access lets the classroom template read frame pixels to find a quiet region.
  return chromium.launch({ channel: "chrome", args: ["--allow-file-access-from-files"] });
}

/** Every contiguous run of words, so any wrapped line can be looked up. */
function wordRuns(words: string[]): string[] {
  const out: string[] = [];
  for (let i = 0; i < words.length; i++) for (let j = i + 1; j <= words.length; j++) out.push(words.slice(i, j).join(" "));
  return out;
}

async function renderOn(page: Page, spec: ThumbSpec, outPath: string): Promise<Record<string, unknown>> {
  fs.mkdirSync(BUILD_DIR, { recursive: true });
  const htmlPath = path.join(BUILD_DIR, `${spec.videoId}${spec.arm ? "-" + spec.arm : ""}.html`);
  fs.writeFileSync(htmlPath, buildPage(spec));
  const errors: string[] = [];
  page.removeAllListeners("pageerror");
  page.on("pageerror", (e) => errors.push(e.message));
  page.removeAllListeners("requestfailed");
  page.on("requestfailed", (r) => errors.push(`failed to load ${r.url()}`));
  await page.goto(fileUrl(htmlPath));
  await page.evaluate(() => document.fonts.ready);

  // 1. Layout decides the hook box.
  const box = await page.evaluate(() => (window as unknown as { prepare: () => Promise<{ w: number; h: number }> }).prepare());

  // 2. Measure the hook's word runs with the page's real fonts.
  const words = spec.hook.trim().split(/\s+/).filter(Boolean);
  const widths = await page.evaluate(async (runs) => {
    const hook = document.getElementById("hook")!;
    const family = getComputedStyle(hook).fontFamily;
    const font = `900 100px ${family}`;
    await document.fonts.load(font, runs.join(" "));
    const ctx = document.createElement("canvas").getContext("2d")!;
    ctx.font = font;
    return Object.fromEntries(runs.map((r) => [r, ctx.measureText(r).width]));
  }, wordRuns(words));
  const LINE_HEIGHT = 1.02; // matches .hook in brand.css
  const measure = (text: string, px: number) => {
    const lines = text.split("\n");
    return {
      w: Math.max(...lines.map((l) => ((widths[l] ?? Infinity) * px) / 100)),
      h: lines.length * LINE_HEIGHT * px,
    };
  };
  const fit = fitHook(words.join(" "), box, { ...HOOK_PX, measure });
  if (!fit) throw new Error(`${spec.videoId}: hook "${spec.hook}" does not fit ${box.w}x${box.h} at ≥${HOOK_PX.min}px`);

  // 3. Place the hook and check the signature rules in the page.
  const check = await page.evaluate(
    ({ lines, px, box }) => {
      const hook = document.getElementById("hook")!;
      const escHtml = (s: string) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;");
      hook.innerHTML = lines.map((l) => `<span class="line" style="width:max-content">${escHtml(l)}</span>`).join("");
      hook.style.fontSize = px + "px";
      (window as unknown as { afterHook?: () => void }).afterHook?.();
      const problems: string[] = [];
      const lineW = Math.max(...[...hook.querySelectorAll<HTMLElement>(".line")].map((e) => e.getBoundingClientRect().width));
      if (lineW > box.w + 1) problems.push(`hook line ${Math.round(lineW)}px wider than box ${box.w}px`);
      if (hook.getBoundingClientRect().height > box.h + 1) problems.push(`hook taller than box ${box.h}px`);
      // Rects for the zone check (done in Node by zoneViolations). A [data-subject]
      // image reports the box its pixels are actually drawn in (object-fit aware),
      // clipped to the frame, so its top 40% is the head region.
      const placed: { name: string; kind: "ink" | "subject"; rect: { x: number; y: number; w: number; h: number } }[] = [];
      for (const el of document.querySelectorAll<HTMLElement>("[data-ink], .chip, .band")) {
        const r = el.getBoundingClientRect();
        placed.push({ name: el.id || el.className, kind: "ink", rect: { x: r.left, y: r.top, w: r.width, h: r.height } });
      }
      for (const img of document.querySelectorAll<HTMLImageElement>("img[data-subject]")) {
        const r = img.getBoundingClientRect();
        const cs = getComputedStyle(img);
        let x = r.left, y = r.top, w = r.width, h = r.height;
        if (cs.objectFit === "contain" && img.naturalWidth) {
          const k = Math.min(r.width / img.naturalWidth, r.height / img.naturalHeight);
          w = img.naturalWidth * k; h = img.naturalHeight * k;
          const [px, py] = cs.objectPosition.split(" ").map((v) => parseFloat(v) / 100);
          x = r.left + (r.width - w) * px; y = r.top + (r.height - h) * py;
        }
        const x0 = Math.max(0, x), y0 = Math.max(0, y), x1 = Math.min(1280, x + w), y1 = Math.min(720, y + h);
        placed.push({ name: img.id || "subject", kind: "subject", rect: { x: x0, y: y0, w: x1 - x0, h: y1 - y0 } });
      }
      return { problems, placed, info: (window as unknown as { __layoutInfo?: unknown }).__layoutInfo ?? null };
    },
    { lines: fit.lines, px: fit.px, box },
  );
  if (errors.length) throw new Error(`${spec.videoId}: page errors: ${errors.join("; ")}`);
  check.problems.push(...zoneViolations(check.placed));
  if (check.problems.length) throw new Error(`${spec.videoId}: ${check.problems.join("; ")}`);

  const jpg = await page.screenshot({ type: "jpeg", quality: JPEG_QUALITY });
  if (jpg.length >= MAX_BYTES) throw new Error(`${spec.videoId}: JPEG is ${jpg.length} bytes (limit ${MAX_BYTES})`);
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, jpg);
  return { px: fit.px, lines: fit.lines.length, bytes: jpg.length, layout: check.info };
}

async function newPage(browser: Browser): Promise<Page> {
  const page = await browser.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 1 });
  // tsx (esbuild keepNames) wraps named functions in __name(); functions sent to
  // page.evaluate carry that call into the page, so define it there.
  await page.addInitScript("window.__name = (f) => f;");
  return page;
}

/** Renders one spec to `outPath` (JPEG). Throws on overflow or a signature violation. */
export async function renderSpec(spec: ThumbSpec, outPath: string): Promise<void> {
  const browser = await launch();
  try {
    await renderOn(await newPage(browser), spec, outPath);
  } finally {
    await browser.close();
  }
}

export function defaultOut(spec: ThumbSpec): string {
  return path.join(OUT_DIR, `${spec.videoId}${spec.arm ? "-" + spec.arm : ""}.jpg`);
}

// ------------------------------------------------------------------ validation context
export type VideoCache = Record<string, { title: string; description: string }>;

export function loadVideoCache(): VideoCache {
  const p = path.join(CACHE, "videos.json");
  return fs.existsSync(p) ? (JSON.parse(fs.readFileSync(p, "utf8")) as VideoCache) : {};
}

function chaptersFor(videoId: string, description: string): Chapter[] | null {
  const fromDescription = parseChapters(description);
  if (fromDescription.length > 0) return fromDescription;
  const file = path.join(EDU_WEB, "scripts", "chapters", `${videoId}.txt`);
  if (fs.existsSync(file)) {
    const chapters = parseChapters(fs.readFileSync(file, "utf8"));
    if (chapters.length > 0) return chapters;
  }
  return null;
}

export function validate(spec: ThumbSpec, cache: VideoCache): string[] {
  const entry = cache[spec.videoId];
  if (!entry) {
    return [
      `no cached title/description in scripts/thumbs/.cache/videos.json; run the video fetch step (videos.list) first`,
    ];
  }
  return validateSpec(spec, {
    title: entry.title,
    chapters: chaptersFor(spec.videoId, entry.description),
    assetExists: (p) => fs.existsSync(path.resolve(EDU_WEB, p)),
  });
}

// ------------------------------------------------------------------ fixtures
const FX = "scripts/thumbs/.cache/fixtures";
const FIXTURE_INPUTS: Record<string, { w: number; h: number; color: string }> = {
  "frame.jpg": { w: 1920, h: 1080, color: "#2f6b4f" },
  "cutout.png": { w: 620, h: 770, color: "#3b4a6b" },
  "art-wide.jpg": { w: 1600, h: 1000, color: "#7a6a4f" },
  "art-portrait.jpg": { w: 800, h: 1200, color: "#6b5a44" },
};

const DIAGRAM_FIXTURE_COURSE: Record<string, ThumbSpec["course"]> = {
  "limit-points": "realanalysis", "determinant-area": "linalg", "potential-well": "phys1", "charge-in-B": "phys2",
  "odd-squares": "discrete", "sentence-diagram": "grammar", "word-forms": "grammar", "vectors-sum": "linalg",
  "tangent-slope": "phys2", capacitor: "phys2", "rc-charge": "phys2", "parallel-wires": "phys2", "two-lines": "linalg",
  "rotate-square": "linalg", "tagged-phrase": "grammar", "compound-sentence": "grammar", projectile: "phys1",
  "terminal-velocity": "phys1",
};
const base = { hookChapter: "0:00", batch: "new" as const };
export const FIXTURES: (ThumbSpec & { name: string })[] = [
  { ...base, name: "classroom", videoId: "fixture-classroom", course: "phys1", lecture: 1, layout: "classroom", hook: "Why x = 5t²", frame: `${FX}/frame.jpg` },
  { ...base, name: "concept", videoId: "fixture-concept", course: "linalg", lecture: 12, layout: "concept", hook: "Arrows that never turn",
    tex: ["A\\mathbf{v} = \\lambda\\mathbf{v}", "\\det(A - \\lambda I) = 0"] },
  { ...base, name: "diagram-with-tex", videoId: "fixture-diagram-with-tex", course: "phys1", lecture: 15, layout: "concept", hook: "Trapped by a hill",
    diagram: { type: "potential-well" }, tex: ["E < U_{\\max}"] },
  { ...base, name: "art-bleed", videoId: "fixture-art-bleed", course: "philosophy", lecture: 3, layout: "art", hook: "Everyone argued here",
    art: `${FX}/art-wide.jpg`, artFocus: [0.5, 0.45] },
  { ...base, name: "art-bust", videoId: "fixture-art-bust", course: "philosophy", lecture: 5, layout: "art", hook: "You live in a cave",
    art: `${FX}/art-portrait.jpg`, artFocus: [0.5, 0.3], caption: "Plato" },
  { ...base, name: "face", videoId: "fixture-face", course: "standalone", lecture: null, layout: "face", hook: "God, proven?",
    cutout: `${FX}/cutout.png`, caption: "Gödel's proof" },
  { ...base, name: "glyph-logic", videoId: "fixture-glyph-logic", course: "logic", lecture: 4, layout: "concept", hook: "∀∃ ≠ ∃∀",
    tex: ["\\forall x\\,\\exists y\\; P(x,y)", "\\exists y\\,\\forall x\\; P(x,y)"] },
  { ...base, name: "glyph-discrete", videoId: "fixture-glyph-discrete", course: "discrete", lecture: 7, layout: "classroom", hook: "n³ beats n!",
    frame: `${FX}/frame.jpg` },
  // one fixture per registered diagram type, so a new type is smoke-rendered automatically
  ...DIAGRAM_TYPES.map((type) => ({
    ...base, name: `diagram-${type}`, videoId: `fixture-diagram-${type}`,
    course: DIAGRAM_FIXTURE_COURSE[type] ?? "standalone", lecture: 4, layout: "concept" as const, hook: "Fixture hook here",
    diagram: { type },
  })),
];

async function ensureFixtureInputs(browser: Browser): Promise<void> {
  for (const [name, { w, h, color }] of Object.entries(FIXTURE_INPUTS)) {
    const p = path.resolve(EDU_WEB, FX, name);
    if (fs.existsSync(p)) continue;
    fs.mkdirSync(path.dirname(p), { recursive: true });
    const page = await browser.newPage({ viewport: { width: w, height: h } });
    await page.setContent(`<body style="margin:0;background:${color}"></body>`);
    await page.screenshot({ path: p, type: name.endsWith(".png") ? "png" : "jpeg", omitBackground: false });
    await page.close();
    console.log(`placeholder ${name} (${w}x${h} ${color})`);
  }
}

// ------------------------------------------------------------------ CLI
function arg(name: string): string | undefined {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
}

async function main(): Promise<void> {
  const browser = await launch();
  const page = await newPage(browser);
  const failures: string[] = [];
  try {
    if (process.argv.includes("--fixture")) {
      await ensureFixtureInputs(browser);
      for (const fx of FIXTURES) {
        const out = path.join(OUT_DIR, `fixture-${fx.name}.jpg`);
        try {
          const info = await renderOn(page, fx, out);
          console.log(`wrote ${shown(path.resolve(out))} ${JSON.stringify(info)}`);
        } catch (e) {
          failures.push((e as Error).message);
        }
      }
    } else {
      let jobs: { spec: ThumbSpec; out: string }[];
      const specPath = arg("--spec");
      const batch = arg("--batch");
      if (specPath) {
        const spec = JSON.parse(fs.readFileSync(specPath, "utf8")) as ThumbSpec;
        jobs = [{ spec, out: arg("--out") ?? defaultOut(spec) }];
      } else if (batch) {
        const dir = path.join(THUMBS, "specs", batch);
        if (!fs.existsSync(dir)) throw new Error(`no spec folder ${path.relative(EDU_WEB, dir)}`);
        jobs = fs
          .readdirSync(dir)
          .filter((f) => f.endsWith(".json"))
          .sort()
          .map((f) => {
            const spec = JSON.parse(fs.readFileSync(path.join(dir, f), "utf8")) as ThumbSpec;
            return { spec, out: defaultOut(spec) };
          });
      } else {
        throw new Error("usage: render.ts --spec <path.json> [--out <file.jpg>] | --batch <lyceum|ab|new> | --fixture");
      }
      const cache = loadVideoCache();
      for (const { spec, out } of jobs) {
        const problems = validate(spec, cache);
        if (problems.length) {
          failures.push(`${spec.videoId}: ${problems.join("; ")}`);
          continue;
        }
        try {
          const info = await renderOn(page, spec, out);
          console.log(`wrote ${shown(path.resolve(out))} ${JSON.stringify(info)}`);
        } catch (e) {
          failures.push((e as Error).message);
        }
      }
    }
  } finally {
    await browser.close();
  }
  if (failures.length) {
    for (const f of failures) console.error(`FAIL ${f}`);
    process.exit(1);
  }
}

if (require.main === module) {
  main().catch((e) => {
    console.error((e as Error).message);
    process.exit(1);
  });
}
