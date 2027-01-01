import fs from "node:fs";
import path from "node:path";
import { compareOddEven, parseStudioCsv, RULE } from "../../lib/thumbs/measure";
import type { LedgerEntry } from "../../lib/thumbs/ledger";
import type { Layout } from "../../lib/thumbs/spec";

// Odd/even experiment readout. Run 6-8 weeks after the "lyceum" batch upload.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/measure.ts --csv <Studio Advanced-mode Content export> [--specs lyceum]
//
// Layout per video = latest ledger entry in batch "lyceum". With --specs lyceum, falls back
// to scripts/thumbs/specs/lyceum/*.json when the ledger has no lyceum entries (e.g. before uploads).

const THUMBS = __dirname;
const arg = (n: string) => { const i = process.argv.indexOf(n); return i >= 0 ? process.argv[i + 1] : undefined; };

const csv = arg("--csv");
if (!csv) { console.error("Usage: measure.ts --csv <export.csv> [--specs lyceum]"); process.exit(1); }

const ledger: LedgerEntry[] = JSON.parse(fs.readFileSync(path.join(THUMBS, "ledger.json"), "utf8"));
const latest = new Map<string, LedgerEntry>();
for (const e of ledger) {
  if (e.batch !== "lyceum") continue;
  const p = latest.get(e.videoId);
  if (!p || e.uploadedAt >= p.uploadedAt) latest.set(e.videoId, e);
}
let source = "ledger (batch lyceum)";
const layouts = new Map<string, Layout>([...latest].map(([id, e]) => [id, e.layout]));
const specsBatch = arg("--specs");
if (layouts.size === 0 && specsBatch) {
  const dir = path.join(THUMBS, "specs", specsBatch);
  for (const f of fs.readdirSync(dir).filter((x) => x.endsWith(".json"))) {
    const s = JSON.parse(fs.readFileSync(path.join(dir, f), "utf8"));
    layouts.set(s.videoId ?? f.replace(/\.json$/, ""), s.layout);
  }
  source = `specs/${specsBatch} (ledger had no lyceum entries)`;
}
if (layouts.size === 0) { console.error("No layouts found: ledger has no lyceum entries. Pass --specs lyceum to use the specs instead."); process.exit(1); }

const rows = parseStudioCsv(fs.readFileSync(csv, "utf8"));
const r = compareOddEven(rows, (id) => layouts.get(id));
const fmt = (a: { impressions: number; ctr: number }) => `${a.impressions.toLocaleString("en-US")} impressions, CTR ${a.ctr.toFixed(2)}%`;
console.log(`Layout source: ${source}`);
console.log(`classroom: ${fmt(r.classroom)}`);
console.log(`concept:   ${fmt(r.concept)}`);
console.log(`gap (classroom - concept): ${(r.classroom.ctr - r.concept.ctr).toFixed(2)} pp`);
console.log(`verdict: ${r.verdict}`);
console.log(`rule: ${RULE}`);
