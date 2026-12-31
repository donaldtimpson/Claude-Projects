import { describe, it, expect } from "vitest";
import { stripYouTubeHeader } from "@/lib/video-description";
import { descriptionChapterStatus, mergeDescription, stripHandChapters } from "@/lib/chapters";

const HEADER = [
  "📘 Free notes, quiz & course test for this lecture: https://timpson-lyceum.vercel.app/courses/c/v",
  "▶️ Full course, in order: https://www.youtube.com/playlist?list=PL1",
  "⏭️ Next lecture: Lecture 2: Limits — https://www.youtube.com/watch?v=x&list=PL1",
  "📱 Take the course with you: the Timpson Lyceum app — https://timpson-lyceum.vercel.app/apps/lyceum",
].join("\n");
const BODY = "We define limits.\n\n__________VIDEO CONTENTS__________\nChapter 2: Limits\n\nChapters\n0:00 Introduction\n4:10 Limits";

describe("stripYouTubeHeader", () => {
  it("drops the header block and keeps the summary and chapters", () => {
    expect(stripYouTubeHeader(`${HEADER}\n\n${BODY}`)).toBe(BODY);
  });
  it("leaves a description without a header alone", () => {
    expect(stripYouTubeHeader(BODY)).toBe(BODY);
  });
  it("only strips leading lines, not emoji lines further down", () => {
    const d = `Intro\n📘 Notes: https://example.com`;
    expect(stripYouTubeHeader(d)).toBe(d);
  });
  it("returns an empty string for a header-only description", () => {
    expect(stripYouTubeHeader(HEADER).trim()).toBe("");
  });
});

describe("stripHandChapters", () => {
  const stale = `${HEADER}\n\nSummary text.\n\n__________VIDEO CONTENTS__________\n0:00 Review\n10:34 Start of war\n1:42:22 Peace`;
  it("removes a stale timestamp list and its banner, keeping header and summary", () => {
    const out = stripHandChapters(stale);
    expect(out).toBe(`${HEADER}\n\nSummary text.`);
    expect(descriptionChapterStatus(out)).toBe("none");
    const merged = mergeDescription(out, [{ seconds: 0, label: "Review" }, { seconds: 347, label: "Army" }, { seconds: 1656, label: "Siege" }]);
    expect(merged.startsWith(`${HEADER}\n\nSummary text.\n\nChapters\n0:00 Review`)).toBe(true);
  });
  it("keeps a banner that still heads other text", () => {
    const d = "__________VIDEO CONTENTS__________\n0:00 A\n1:00 B\n2:00 C\nChapter 4 outline";
    expect(stripHandChapters(d)).toBe("__________VIDEO CONTENTS__________\nChapter 4 outline");
  });
});
