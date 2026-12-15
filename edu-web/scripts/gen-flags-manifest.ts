import { createHash } from "node:crypto";
import { readdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";

// Writes lib/mobile/flags-manifest.json — a content hash per state flag in public/flags —
// so the mobile content manifest can tell the apps which flag images changed. Re-run after
// adding or replacing a flag:  npx tsx scripts/gen-flags-manifest.ts
const dir = join(process.cwd(), "public/flags");
const flags = readdirSync(dir)
  .filter((f) => f.endsWith(".png"))
  .sort()
  .map((f) => {
    const bytes = readFileSync(join(dir, f));
    return { name: f, version: createHash("sha256").update(bytes).digest("hex").slice(0, 16), bytes: bytes.length };
  });
writeFileSync(join(process.cwd(), "lib/mobile/flags-manifest.json"), JSON.stringify(flags, null, 1) + "\n");
console.log(`✓ ${flags.length} flags`);
