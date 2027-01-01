import { describe, expect, it } from "vitest";
import { DURATION_ZONE, headRect, zoneViolations } from "@/lib/thumbs/zone";

describe("headRect", () => {
  it("is the top 40% of the subject's box", () => {
    expect(headRect({ x: 700, y: 100, w: 500, h: 600 })).toEqual({ x: 700, y: 100, w: 500, h: 240 });
  });
});

describe("zoneViolations", () => {
  it("flags text that reaches into the duration-stamp corner", () => {
    const v = zoneViolations([{ name: "hook", kind: "ink", rect: { x: 900, y: 580, w: 200, h: 60 } }]);
    expect(v).toEqual(["hook reaches into the bottom-right duration-stamp zone"]);
  });

  it("lets a subject's torso run under the stamp", () => {
    // Head (top 40%) ends at y=306, above the zone; the body below is fine.
    const v = zoneViolations([{ name: "cutout", kind: "subject", rect: { x: 720, y: 30, w: 560, h: 690 } }]);
    expect(v).toEqual([]);
  });

  it("flags a subject whose head sits in the corner", () => {
    const v = zoneViolations([{ name: "cutout", kind: "subject", rect: { x: 1000, y: 520, w: 260, h: 400 } }]);
    expect(v).toEqual(["cutout head reaches into the bottom-right duration-stamp zone"]);
  });

  it("flags anything that leaves the frame", () => {
    const v = zoneViolations([{ name: "chip", kind: "ink", rect: { x: -4, y: 30, w: 200, h: 40 } }]);
    expect(v).toEqual(["chip leaves the frame"]);
  });

  it("ignores empty boxes and touching edges", () => {
    const z = DURATION_ZONE;
    const v = zoneViolations([
      { name: "a", kind: "ink", rect: { x: z.x, y: z.y, w: 0, h: 0 } },
      { name: "b", kind: "ink", rect: { x: z.x - 100, y: z.y - 50, w: 100, h: 50 } },
    ]);
    expect(v).toEqual([]);
  });
});
