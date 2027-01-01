import fs from "node:fs";
import path from "node:path";
import { getAccessToken } from "../../lib/youtube-oauth";
import { planUploads, remainingToday, uploadsToday, runUploads, UNITS_PER_UPLOAD, type LedgerEntry, type UploadItem } from "../../lib/thumbs/ledger";
import { reviewProblems, sha256Hex, type ReviewManifest } from "../../lib/thumbs/reviewed";
import type { ThumbSpec } from "../../lib/thumbs/spec";

// Uploads rendered thumbnails with thumbnails.set (50 quota units each).
//
// Usage (from edu-web/):
//   npx tsx --env-file=.env scripts/thumbs/upload.ts --batch <lyceum|new> [--approved ids.json] [--cap 80] [--dry-run]
//
// --approved is a JSON array of video ids; without it, --dry-run treats every spec as approved.
// For lyceum, build it from the review page's db docs with approved-ids.ts (choice "keep" =
// approved). Batch lyceum also needs scripts/thumbs/.cache/review/lyceum/reviewed.json (written by
// review-page.ts): every approved image must be byte-identical (sha256) to the one Donald saw, or
// the run stops naming the video. The `new` batch (auto path, no review page) is exempt.
// Never runs a real upload before 2027-01-02 (local date), and never serves the `ab` batch
// (those arms are created in Studio, not uploaded here). A ledger entry is appended after each
// confirmed 200; a quota error stops the run.

const THUMBS = path.resolve(__dirname);
const OUT_DIR = path.join(THUMBS, ".cache", "out");
const LEDGER = path.join(THUMBS, "ledger.json");
const NOT_BEFORE = "2027-01-02";
const DEFAULT_CAP = 80;

const arg = (name: string) => {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
};

function localDate(d = new Date()): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

const readLedger = (): LedgerEntry[] => JSON.parse(fs.readFileSync(LEDGER, "utf8")) as LedgerEntry[];
const appendLedger = (e: LedgerEntry) => fs.writeFileSync(LEDGER, JSON.stringify([...readLedger(), e], null, 2) + "\n");

async function main(): Promise<void> {
  const batch = arg("--batch");
  const dryRun = process.argv.includes("--dry-run");
  if (!batch) throw new Error("usage: upload.ts --batch <lyceum|new> [--approved ids.json] [--cap 80] [--dry-run]");
  if (batch === "ab") throw new Error("refusing the ab batch: A/B arms are created in Studio, never uploaded with thumbnails.set");
  if (batch !== "lyceum" && batch !== "new") throw new Error(`unknown batch "${batch}"`);
  if (!dryRun && localDate() < NOT_BEFORE) throw new Error(`refusing to upload before ${NOT_BEFORE} (today is ${localDate()}); use --dry-run`);

  const cap = Number(arg("--cap") ?? DEFAULT_CAP);
  if (!Number.isInteger(cap) || cap < 1 || cap > DEFAULT_CAP) throw new Error(`--cap must be 1-${DEFAULT_CAP}`);

  const dir = path.join(THUMBS, "specs", batch);
  const specs = fs
    .readdirSync(dir)
    .filter((f) => f.endsWith(".json"))
    .sort()
    .map((f) => JSON.parse(fs.readFileSync(path.join(dir, f), "utf8")) as ThumbSpec);

  const approvedPath = arg("--approved");
  if (!approvedPath && !dryRun) throw new Error("--approved <ids.json> is required for a real upload");
  const approved = new Set<string>(approvedPath ? (JSON.parse(fs.readFileSync(approvedPath, "utf8")) as string[]) : specs.map((s) => s.videoId));

  const items: UploadItem[] = [];
  for (const spec of specs) {
    const file = path.join(OUT_DIR, `${spec.videoId}.jpg`);
    if (!fs.existsSync(file)) {
      if (approved.has(spec.videoId)) throw new Error(`${spec.videoId}: not rendered (${path.relative(process.cwd(), file)}); run render.ts --batch ${batch}`);
      continue;
    }
    const sha256 = sha256Hex(fs.readFileSync(file));
    items.push({ videoId: spec.videoId, file, sha256, layout: spec.layout, batch });
  }

  if (batch === "lyceum") {
    const manifestPath = path.join(THUMBS, ".cache", "review", batch, "reviewed.json");
    const manifest = fs.existsSync(manifestPath) ? (JSON.parse(fs.readFileSync(manifestPath, "utf8")) as ReviewManifest) : null;
    const checked = items.filter((it) => approved.has(it.videoId));
    const problems = reviewProblems(manifest, checked.map((it) => ({ docId: it.videoId, videoId: it.videoId, sha256: it.sha256 })), batch);
    if (problems.length) throw new Error(`refusing: ${problems.length} image(s) not as reviewed\n  ${problems.join("\n  ")}`);
    console.log(`review manifest: ${checked.length} approved image(s) match the reviewed images`);
  }

  const ledger = readLedger();
  const now = new Date();
  const remaining = remainingToday(cap, ledger, now);
  const plan = planUploads(items, approved, ledger, remaining);
  console.log(`${uploadsToday(ledger, now)} uploaded today; ${remaining} of ${cap} remain today`);
  console.log(`${plan.length} thumbnails to upload, ${plan.length * UNITS_PER_UPLOAD} quota units`);
  if (dryRun) {
    for (const p of plan) console.log(`  ${p.videoId}  ${p.layout}  ${p.sha256.slice(0, 10)}`);
    console.log("dry run: nothing uploaded");
    return;
  }

  const res = await runUploads(plan, {
    fetch: (url, init) => fetch(url, init),
    now: () => new Date(),
    appendLedger,
    readFile: (f) => fs.readFileSync(f),
    getToken: getAccessToken,
  });
  console.log(`uploaded ${res.uploaded}, failed ${res.failed.length}${res.failed.length ? ` (${res.failed.join(", ")})` : ""}`);
  if (res.quotaStopped) {
    console.error("quota exceeded: stopped the run");
    process.exit(2);
  }
  if (res.failed.length) process.exit(1);
}

main().catch((e) => {
  console.error((e as Error).message);
  process.exit(1);
});
