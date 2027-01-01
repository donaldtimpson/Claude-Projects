import { describe, it, expect } from "vitest";
import fs from "node:fs";
import path from "node:path";

const ROOT = path.join(__dirname, "..", "scripts", "thumbs", "assets");
const ALLOWED = ["PD", "CC0", "CC-BY-4.0", "CC-BY-SA-4.0", "own"];

function walk(dir: string): string[] {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap((e) => {
    const p = path.join(dir, e.name);
    return e.isDirectory() ? walk(p) : [p];
  });
}

describe("thumbs assets", () => {
  type Source = { licence: string; source: string; credit?: string };
  const sources = JSON.parse(fs.readFileSync(path.join(ROOT, "sources.json"), "utf8")) as Record<string, Source>;
  const files = walk(ROOT)
    .map((p) => path.relative(ROOT, p).split(path.sep).join("/"))
    .filter((p) => p !== "sources.json" && p !== "README.md" && !p.endsWith(".DS_Store"));

  it("every asset has a sources.json entry with an allowed licence", () => {
    for (const f of files) {
      expect(sources[f], `missing sources.json entry for ${f}`).toBeDefined();
      expect(ALLOWED, `bad licence for ${f}`).toContain(sources[f].licence);
      expect(typeof sources[f].source).toBe("string");
    }
  });

  it("CC-BY entries carry a credit", () => {
    for (const [k, v] of Object.entries(sources)) {
      if (String(v.licence).startsWith("CC-BY")) expect(v.credit, k).toBeTruthy();
    }
  });

  it("has no stale entries", () => {
    for (const k of Object.keys(sources)) expect(files, k).toContain(k);
  });
});
