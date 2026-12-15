import { createHash } from "node:crypto";
import grammarLessons from "@/lib/drills/grammar/data/lessons.json";
import grammarPractice from "@/lib/drills/grammar/data/grammar.json";
import geoCapitals from "@/lib/drills/geo/data/capitals.json";
import geoUsStates from "@/lib/drills/geo/data/us-states.json";
import geoWorld from "@/lib/drills/geo/data/world-countries.json";
import flags from "./flags-manifest.json";

// Content the mobile apps keep on the device for offline use. The repo copy (built by
// tools/grammar/build_app_content.py and the geo data) is the single source: the apps
// fetch /api/mobile/v1/content, download any pack whose `version` changed from
// /api/mobile/v1/content/<name>, cache it, and fall back to the copy shipped in the app.
// `file` is the name the apps already use for their bundled copy.
const SOURCES: Record<string, { file: string; data: unknown }> = {
  "grammar-lessons": { file: "lessons.json", data: grammarLessons },
  "grammar-practice": { file: "grammar.json", data: grammarPractice },
  "geo-capitals": { file: "capitals.json", data: geoCapitals },
  "geo-us-states": { file: "us-states.json", data: geoUsStates },
  "geo-world": { file: "world-countries.json", data: geoWorld },
};

export type ContentPack = { name: string; file: string; version: string; bytes: number; body: string };

export const CONTENT_PACKS: ContentPack[] = Object.entries(SOURCES).map(([name, { file, data }]) => {
  const body = JSON.stringify(data);
  return { name, file, body, bytes: Buffer.byteLength(body), version: createHash("sha256").update(body).digest("hex").slice(0, 16) };
});

export const FLAG_FILES: { name: string; version: string; bytes: number; url: string }[] =
  flags.map((f) => ({ ...f, url: `/api/mobile/v1/asset/flags/${f.name}` }));

export function contentPack(name: string): ContentPack | undefined {
  return CONTENT_PACKS.find((p) => p.name === name);
}
