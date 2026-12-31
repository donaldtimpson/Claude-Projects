import { describe, expect, it } from "vitest";
import { DIAGRAM_TYPES, diagramSvg, texRows } from "@/lib/thumbs/diagrams";

const REQUIRED = [
  "limit-points",
  "determinant-area",
  "potential-well",
  "charge-in-B",
  "odd-squares",
  "sentence-diagram",
  "word-forms",
  "vectors-sum",
];

describe("diagramSvg", () => {
  it("registers the required types", () => {
    for (const t of REQUIRED) expect(DIAGRAM_TYPES).toContain(t);
  });

  for (const t of REQUIRED) {
    it(`${t} returns a self-contained svg`, () => {
      const svg = diagramSvg(t);
      expect(svg.startsWith("<svg")).toBe(true);
      expect(svg).toContain("viewBox");
      expect(svg.trim().endsWith("</svg>")).toBe(true);
      expect(svg).not.toContain("NaN");
      expect(svg).not.toContain("undefined");
    });
  }

  it("throws on an unknown type", () => {
    expect(() => diagramSvg("nope")).toThrow("Unknown diagram type: nope");
  });

  it("computes the determinant from params (det [[3,1],[1,2]] = 5)", () => {
    const svg = diagramSvg("determinant-area");
    expect(svg).toMatch(/>\s*5\s*</);
    const other = diagramSvg("determinant-area", { a: 2, b: 0, c: 1, d: 4 });
    expect(other).toMatch(/>\s*8\s*</);
  });

  it("sums vectors correctly", () => {
    const svg = diagramSvg("vectors-sum", { u: [3, 1], v: [1, 2] });
    expect(svg).toContain("u+v=(4, 3)");
  });

  it("takes colours from params", () => {
    expect(diagramSvg("odd-squares", { accent: "#123456" })).toContain("#123456");
  });
});

describe("texRows", () => {
  it("renders KaTeX html", () => {
    expect(texRows(["x^2"])).toContain("katex");
  });
});
