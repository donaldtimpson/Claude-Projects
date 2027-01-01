import { describe, expect, it } from "vitest";
import { courseKeyFor } from "@/lib/thumbs/subjects";
import { parseChapters } from "@/lib/thumbs/chapters";
import { defaultLayout, validateSpec } from "@/lib/thumbs/assign";
import type { CourseKey } from "@/lib/thumbs/spec";
import type { ThumbSpec } from "@/lib/thumbs/spec";

describe("defaultLayout", () => {
  it("alternates classroom/concept for phys2, linalg, grammar", () => {
    expect(defaultLayout("phys2", 9)).toBe("classroom");
    expect(defaultLayout("phys2", 8)).toBe("concept");
    expect(defaultLayout("linalg", 0)).toBe("concept");
    expect(defaultLayout("grammar", 11)).toBe("classroom");
  });
  it("uses classroom for other STEM, art for humanities, face for standalone", () => {
    expect(defaultLayout("topology", 11)).toBe("classroom");
    expect(defaultLayout("rome", 13)).toBe("art");
    expect(defaultLayout("philosophy", 2)).toBe("art");
    expect(defaultLayout("standalone", null)).toBe("face");
  });
});

describe("courseKeyFor", () => {
  const cases: [string, CourseKey][] = [
    ["University Physics I (2025)", "phys1"],
    ["University Physics II (2026) – Electricity & Magnetism", "phys2"],
    ["Physics", "phys1"],
    ["Linear Algebra (2026)", "linalg"],
    ["Beginning Grammar (2026)", "grammar"],
    ["General Topology (Point Set Topology)", "topology"],
    ["Topology (2020)", "topology"],
    ["Calculus 1 (2024)", "calc1"],
    ["Calculus (2021)", "calc1"],
    ["Discrete Math (2025)", "discrete"],
    ["First-Order Predicate Logic (2024)", "logic"],
    ["Logic (Math and Philosophy)", "logic"],
    ["Logic (2020)", "logic"],
    ["Computation Theory", "computation"],
    ["Real Analysis (2020)", "realanalysis"],
    ["Geometry (2024)", "geometry"],
    ["Intermediate Algebra (2023)", "algebra"],
    ["College Algebra", "algebra"],
    ["History of Philosophy (2024)", "philosophy"],
    ["Philosophy (2021)", "philosophy"],
    ["History of Rome – Titus Livius (2025)", "rome"],
  ];
  it.each(cases)("%s -> %s", (title, key) => {
    expect(courseKeyFor(title)).toBe(key);
  });
  it("returns null for unknown titles", () => {
    expect(courseKeyFor("Underwater Basket Weaving")).toBeNull();
  });
});

describe("parseChapters", () => {
  it("parses m:ss and h:mm:ss lines", () => {
    const got = parseChapters("0:00 Intro\n12:30 Galileo\n1:24:00 Hausdorff");
    expect(got.map((c) => c.t)).toEqual([0, 750, 5040]);
    expect(got[1].label).toBe("Galileo");
  });
  it("ignores prose and links in a YouTube description", () => {
    const text = [
      "Notes and quizzes: https://example.com/watch?t=1:23",
      "Chapters:",
      "0:00 Course overview",
      "  12:30 Galileo",
      "Subscribe for more!",
      "1:24:00 Hausdorff",
      "Lecture 9 at 3:00 is great",
    ].join("\n");
    expect(parseChapters(text)).toEqual([
      { t: 0, label: "Course overview" },
      { t: 750, label: "Galileo" },
      { t: 5040, label: "Hausdorff" },
    ]);
  });
});

const chapters = [
  { t: 0, label: "Intro" },
  { t: 750, label: "Galileo" },
  { t: 5040, label: "Hausdorff" },
];
const ctx = {
  title: "Determinants and their Properties – Lecture 9",
  chapters: chapters as { t: number; label: string }[] | null,
  assetExists: () => true,
};
const valid: ThumbSpec = {
  videoId: "abc",
  course: "linalg",
  lecture: 9,
  layout: "classroom",
  hook: "Volume Scaling Factor",
  hookChapter: "12:30",
  late: true,
  frame: "frames/abc.jpg",
  batch: "new",
};

describe("validateSpec", () => {
  it("accepts a valid spec", () => {
    expect(validateSpec(valid, ctx)).toEqual([]);
  });
  it("rejects hooks over 4 words", () => {
    expect(validateSpec({ ...valid, hook: "one two three four five" }, ctx)).toContain(
      "hook has 5 words (max 4)",
    );
  });
  it("rejects hooks that repeat the title", () => {
    expect(validateSpec({ ...valid, hook: "Determinants" }, ctx)).toContain("hook repeats the title");
  });
  it("rejects a hookChapter that is not a chapter start", () => {
    expect(validateSpec({ ...valid, hookChapter: "9:99" }, ctx)).toContain(
      "hookChapter 9:99 is not a chapter start",
    );
  });
  it("requires late for chapters after 10:00", () => {
    const s = { ...valid, hookChapter: "1:24:00", late: undefined };
    expect(validateSpec(s, ctx)).toContain("chapter starts after 10:00; mark late: true");
  });
  it("allows a late chapter when marked late", () => {
    expect(validateSpec({ ...valid, hookChapter: "1:24:00", late: true }, ctx)).toEqual([]);
  });
  it("validateSpec reports missing chapters", () => {
    expect(validateSpec(valid, { ...ctx, chapters: null })).toContain("no published chapters");
  });
  it("treats 0:00 as always valid, even without chapters", () => {
    const s = { ...valid, hookChapter: "0:00", late: undefined };
    expect(validateSpec(s, { ...ctx, chapters: null })).toEqual([]);
    expect(validateSpec(s, ctx)).toEqual([]);
  });
  it("rejects downloads/ and .parity/ asset paths", () => {
    expect(validateSpec({ ...valid, frame: "public/downloads/x.jpg" }, ctx)).toContain(
      "asset path must not reference downloads/ or .parity/",
    );
    expect(validateSpec({ ...valid, frame: ".parity/x.jpg" }, ctx)).toContain(
      "asset path must not reference downloads/ or .parity/",
    );
  });
  it("reports missing asset files", () => {
    expect(validateSpec(valid, { ...ctx, assetExists: () => false })).toContain(
      "asset not found: frames/abc.jpg",
    );
  });
  it("classroom layout needs frame", () => {
    expect(validateSpec({ ...valid, frame: undefined }, ctx)).toContain("classroom layout needs frame");
  });
  it("art layout needs art", () => {
    expect(validateSpec({ ...valid, layout: "art", frame: undefined }, ctx)).toContain("art layout needs art");
  });
  it("concept layout needs diagram or tex", () => {
    expect(validateSpec({ ...valid, layout: "concept", frame: undefined }, ctx)).toContain(
      "concept layout needs diagram or tex",
    );
    expect(
      validateSpec({ ...valid, layout: "concept", frame: undefined, tex: ["x^2"] }, ctx),
    ).toEqual([]);
  });
});
