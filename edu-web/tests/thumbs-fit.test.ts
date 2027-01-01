import { describe, expect, it } from "vitest";
import { fitFontSize, fitHook } from "@/lib/thumbs/fit";

// Fake monospace-ish measure: each char is 0.6em wide, each line 1.1em tall.
const measure = (text: string, px: number) => {
  const lines = text.split("\n");
  return {
    w: px * 0.6 * Math.max(...lines.map((l) => l.length)),
    h: px * 1.1 * lines.length,
  };
};

describe("fitFontSize", () => {
  it("gives a short hook the max size", () => {
    expect(fitFontSize("Why", { w: 1000, h: 400 }, { max: 160, min: 60, measure })).toBe(160);
  });

  it("gives a long hook a size between min and max", () => {
    const px = fitFontSize("Eigenvectors never turn", { w: 700, h: 400 }, { max: 200, min: 40, measure });
    expect(px).not.toBeNull();
    expect(px!).toBeGreaterThan(40);
    expect(px!).toBeLessThan(200);
    // "Eigenvectors" (12 chars) must fit the width on its own line.
    expect(px! * 0.6 * 12).toBeLessThanOrEqual(700);
  });

  it("returns the largest size that fits", () => {
    const opts = { max: 200, min: 40, measure };
    const box = { w: 700, h: 400 };
    const px = fitFontSize("Eigenvectors never turn", box, opts)!;
    expect(fitFontSize("Eigenvectors never turn", box, { ...opts, min: px + 1 })).toBeNull();
  });

  it("returns null when not even min fits", () => {
    expect(
      fitFontSize("Supercalifragilistic", { w: 300, h: 100 }, { max: 120, min: 60, measure }),
    ).toBeNull();
  });

  it("never uses more than 3 lines", () => {
    // Four long words, tall narrow box: 4 lines would allow a bigger size.
    const box = { w: 400, h: 2000 };
    const px = fitFontSize("aaaaaa bbbbbb cccccc dddddd", box, { max: 300, min: 10, measure })!;
    const { lines } = fitHook("aaaaaa bbbbbb cccccc dddddd", box, { max: 300, min: 10, measure })!;
    expect(lines.length).toBeLessThanOrEqual(3);
    expect(px * 0.6 * 6).toBeLessThan(400);
  });
});

describe("fitHook", () => {
  it("returns the wrapped lines used at the chosen size", () => {
    const r = fitHook("n³ beats n!", { w: 400, h: 400 }, { max: 160, min: 40, measure });
    expect(r).not.toBeNull();
    expect(r!.lines.join(" ")).toBe("n³ beats n!");
    expect(measure(r!.lines.join("\n"), r!.px).w).toBeLessThanOrEqual(400);
  });

  it("never breaks a line next to an operator", () => {
    // 420 fits 7 chars at 100px: greedy would give "Why x =" / "5t²".
    const r = fitHook("Why x = 5t²", { w: 420, h: 400 }, { max: 100, min: 40, measure });
    expect(r).toEqual({ px: 100, lines: ["Why", "x = 5t²"] });
  });
});
