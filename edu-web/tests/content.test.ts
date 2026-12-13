import { describe, expect, it } from "vitest";
import { createHash } from "node:crypto";
import { existsSync } from "node:fs";
import { join } from "node:path";
import { GET as manifest } from "@/app/api/mobile/v1/content/route";
import { GET as packRoute } from "@/app/api/mobile/v1/content/[pack]/route";

// The mobile content manifest: every pack the apps cache offline, served exactly as hashed.
describe("mobile content packs", () => {
  it("lists the grammar and geography packs and all 50 flags", async () => {
    const body = await (await manifest()).json();
    expect(body.packs.map((p: { name: string }) => p.name).sort()).toEqual(
      ["geo-capitals", "geo-us-states", "geo-world", "grammar-lessons", "grammar-practice"],
    );
    expect(body.flags).toHaveLength(50);
    // Each flag's version must be its PNG's real hash — regenerate with scripts/gen-flags-manifest.ts
    // after editing a flag, or every device downloads it, fails the check, and retries forever.
    const { readFileSync } = await import("node:fs");
    for (const f of body.flags) {
      const path = join(process.cwd(), "public", f.url.replace("/api/mobile/v1/asset", ""));
      expect(existsSync(path)).toBe(true);
      expect(createHash("sha256").update(readFileSync(path)).digest("hex").slice(0, 16), f.name).toBe(f.version);
    }
  });

  it("serves each pack with a body that matches its version, and 304s on a matching ETag", async () => {
    const body = await (await manifest()).json();
    for (const p of body.packs) {
      const res = await packRoute(new Request(`http://x${p.url}`), { params: Promise.resolve({ pack: p.name }) });
      const text = await res.text();
      expect(createHash("sha256").update(text).digest("hex").slice(0, 16)).toBe(p.version);
      expect(() => JSON.parse(text)).not.toThrow();
      const again = await packRoute(new Request(`http://x${p.url}`, { headers: { "if-none-match": `"${p.version}"` } }),
        { params: Promise.resolve({ pack: p.name }) });
      expect(again.status).toBe(304);
    }
  });

  it("404s an unknown pack", async () => {
    const res = await packRoute(new Request("http://x/nope"), { params: Promise.resolve({ pack: "nope" }) });
    expect(res.status).toBe(404);
  });

  it("serves 20 grammar lesson drills", async () => {
    const res = await packRoute(new Request("http://x"), { params: Promise.resolve({ pack: "grammar-lessons" }) });
    const data = await res.json();
    const drills = Array.isArray(data) ? data : data.drills;
    expect(drills.filter((d: { slug: string }) => /^lesson-\d+$/.test(d.slug))).toHaveLength(20);
  });
});

import { GET as assetRoute } from "@/app/api/mobile/v1/asset/[...path]/route";

describe("mobile asset route", () => {
  const get = (path: string[]) => assetRoute(new Request("http://x"), { params: Promise.resolve({ path }) });
  it("serves a flag and a category cover as PNG", async () => {
    for (const p of [["flags", "us-ca.png"], ["categories", "history.png"]]) {
      const res = await get(p);
      expect(res.status).toBe(200);
      expect(res.headers.get("content-type")).toBe("image/png");
    }
  });
  it("refuses other folders, traversal, and non-PNGs", async () => {
    for (const p of [["..", "package.json"], ["flags", "..", "x.png"], ["jr", "a.png"], ["flags", "us-ca.svg"], ["flags", "missing.png"]]) {
      expect((await get(p)).status).toBe(404);
    }
  });
});

// The apps ship a copy of every pack as their offline fallback. If a bundled copy differs
// from the served body, every fresh install re-downloads it — so they must stay byte-identical
// (tools/grammar/build_app_content.py writes them all).
describe("bundled app copies", () => {
  it("match the served pack byte for byte on iOS and Android", async () => {
    const { readFileSync } = await import("node:fs");
    const body = await (await manifest()).json();
    const ios: Record<string, string> = { "lessons.json": "Grammar", "grammar.json": "Grammar" };
    for (const p of body.packs) {
      for (const path of [
        join(process.cwd(), "../edu-ios/Resources", ios[p.file] ?? "Geo", p.file),
        join(process.cwd(), "../edu-android/app/src/main/assets/drills", p.file),
      ]) {
        const v = createHash("sha256").update(readFileSync(path)).digest("hex").slice(0, 16);
        expect(v, path).toBe(p.version);
      }
    }
  });
});
