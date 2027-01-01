import fs from "node:fs";
import path from "node:path";
import type { ThumbSpec } from "../../lib/thumbs/spec";
import { defaultLayout } from "../../lib/thumbs/assign";
import { DIAGRAM_TYPES } from "../../lib/thumbs/diagrams";
import { loadVideoCache, validate } from "./render";

// Validates thumbnail specs without rendering: validateSpec (hook length, title
// overlap, chapter start, assets) against the titles and live descriptions in
// scripts/thumbs/.cache/videos.json (run fetch-videos.ts first), plus batch rules:
// file name = videoId[-arm], `batch` matches the folder, lyceum specs use the
// default layout, A/B specs carry their arm, new classroom specs carry a face box, every asset has a sources.json row,
// diagram types exist.
//
// Usage (from edu-web/): npx tsx scripts/thumbs/check-specs.ts [--batch <name>]
// (no --batch = every folder under scripts/thumbs/specs/). One line per error; exit 1 if any.

const EDU_WEB = path.resolve(__dirname, "../..");
const THUMBS = path.join(EDU_WEB, "scripts", "thumbs");
const SPECS = path.join(THUMBS, "specs");
const ASSETS_PREFIX = "scripts/thumbs/assets/";

function arg(name: string): string | undefined {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
}

export function checkBatch(batch: string, specs: { file: string; spec: ThumbSpec }[], sources: Record<string, unknown>): string[] {
  const cache = loadVideoCache();
  const errors: string[] = [];
  for (const { file, spec } of specs) {
    const where = `${batch}/${file}`;
    const add = (m: string) => errors.push(`${where}: ${m}`);
    const expected = `${spec.videoId}${spec.arm ? "-" + spec.arm : ""}.json`;
    if (file !== expected) add(`file name should be ${expected}`);
    if (spec.batch !== batch) add(`batch is "${spec.batch}", folder is "${batch}"`);
    if (batch === "lyceum" && spec.layout !== defaultLayout(spec.course, spec.lecture)) {
      add(`layout ${spec.layout} is not the default ${defaultLayout(spec.course, spec.lecture)} for ${spec.course} L${spec.lecture}`);
    }
    if (batch === "ab" && spec.arm !== "B" && spec.arm !== "C") add("A/B spec needs arm B or C");
    // Nobody looks at the frame on the automatic path, so the hook must be placed by the face box.
    if (batch === "new" && spec.layout === "classroom" && !spec.face) add("new classroom spec needs face (from new-upload.ts --frame)");
    if (spec.diagram && !DIAGRAM_TYPES.includes(spec.diagram.type)) add(`unknown diagram type ${spec.diagram.type}`);
    for (const p of [spec.frame, spec.cutout, spec.art]) {
      if (!p) continue;
      if (!p.startsWith(ASSETS_PREFIX)) add(`asset ${p} must live under ${ASSETS_PREFIX}`);
      else if (!sources[p.slice(ASSETS_PREFIX.length)]) add(`asset ${p} has no sources.json row`);
    }
    for (const m of validate(spec, cache)) add(m);
  }
  // A/B arms of one video must differ (layout or asset), or the test teaches nothing.
  if (batch === "ab") {
    const byVideo = new Map<string, ThumbSpec[]>();
    for (const { spec } of specs) byVideo.set(spec.videoId, [...(byVideo.get(spec.videoId) ?? []), spec]);
    for (const [id, arms] of byVideo) {
      if (arms.length !== 2) errors.push(`ab/${id}: expected arms B and C, found ${arms.length}`);
      else if (arms[0].layout === arms[1].layout && arms[0].art === arms[1].art && arms[0].frame === arms[1].frame) {
        errors.push(`ab/${id}: arms B and C are not different`);
      }
    }
  }
  return errors;
}

function main(): void {
  const only = arg("--batch");
  const batches = only ? [only] : fs.existsSync(SPECS) ? fs.readdirSync(SPECS).filter((d) => fs.statSync(path.join(SPECS, d)).isDirectory()) : [];
  const sources = JSON.parse(fs.readFileSync(path.join(THUMBS, "assets", "sources.json"), "utf8")) as Record<string, unknown>;
  let total = 0;
  const errors: string[] = [];
  for (const batch of batches) {
    const dir = path.join(SPECS, batch);
    const files = fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => f.endsWith(".json")).sort() : [];
    const specs: { file: string; spec: ThumbSpec }[] = [];
    for (const file of files) {
      try {
        specs.push({ file, spec: JSON.parse(fs.readFileSync(path.join(dir, file), "utf8")) as ThumbSpec });
      } catch (e) {
        errors.push(`${batch}/${file}: invalid JSON (${(e as Error).message})`);
      }
    }
    total += specs.length;
    errors.push(...checkBatch(batch, specs, sources));
  }
  for (const e of errors) console.log(e);
  console.log(`${total} specs, ${errors.length} errors`);
  process.exit(errors.length ? 1 : 0);
}

if (require.main === module) main();
