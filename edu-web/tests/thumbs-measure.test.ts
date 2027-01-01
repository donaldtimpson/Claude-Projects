import { describe, it, expect } from "vitest";
import fs from "node:fs";
import path from "node:path";
import { compareOddEven, parseStudioCsv } from "../lib/thumbs/measure";
import type { Layout } from "../lib/thumbs/spec";

const L = (m: Record<string, Layout>) => (id: string) => m[id];
const rows = (a: [number, number], b: [number, number]) => [
  { videoId: "a", impressions: a[0], ctr: a[1] },
  { videoId: "b", impressions: b[0], ctr: b[1] },
];
const map = L({ a: "classroom", b: "concept" });

describe("compareOddEven", () => {
  it("classroom wins with 0.4 pp and enough impressions", () => {
    const r = compareOddEven(rows([3000, 3.0], [3000, 2.6]), map);
    expect(r.verdict).toBe("classroom");
    expect(r.classroom.ctr).toBeCloseTo(3.0);
    expect(r.concept.impressions).toBe(3000);
  });
  it("concept wins symmetrically", () => {
    expect(compareOddEven(rows([3000, 2.6], [3000, 3.0]), map).verdict).toBe("concept");
  });
  it("0.2 pp gap is a tie", () => {
    expect(compareOddEven(rows([3000, 2.8], [3000, 2.6]), map).verdict).toBe("tie");
  });
  it("1,500 impressions on one arm is a tie", () => {
    expect(compareOddEven(rows([3000, 3.5], [1500, 2.0]), map).verdict).toBe("tie");
  });
  it("weights CTR by impressions and ignores unmapped videos", () => {
    const r = compareOddEven(
      [...rows([1000, 4.0], [2500, 2.0]), { videoId: "a2", impressions: 3000, ctr: 2.0 }, { videoId: "z", impressions: 9999, ctr: 9 }],
      L({ a: "classroom", a2: "classroom", b: "concept" }),
    );
    expect(r.classroom.impressions).toBe(4000);
    expect(r.classroom.ctr).toBeCloseTo(2.5);
  });
});

describe("parseStudioCsv", () => {
  const fixture = fs.readFileSync(path.join(__dirname, "fixtures", "studio-export.csv"), "utf8");
  it("skips Total and non-numeric rows, handles quoted commas", () => {
    const r = parseStudioCsv(fixture);
    expect(r.map((x) => x.videoId)).toEqual(["aaaaaaaaaaa", "bbbbbbbbbbb", "ddddddddddd"]);
    expect(r[0]).toEqual({ videoId: "aaaaaaaaaaa", impressions: 3000, ctr: 3.0 });
  });
  it("finds columns by header name, any order/case", () => {
    const r = parseStudioCsv("impressions click-through rate (%),IMPRESSIONS,content\n2.5,100,xyz\n");
    expect(r).toEqual([{ videoId: "xyz", impressions: 100, ctr: 2.5 }]);
  });
  it("fails clearly on a missing column", () => {
    expect(() => parseStudioCsv("Content,Impressions\nx,1\n")).toThrow(/Impressions click-through rate/);
  });
});
