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

describe("diagrams added for the Lyceum batch", () => {
  it("every registered type renders without NaN/undefined", () => {
    for (const t of DIAGRAM_TYPES) {
      const svg = diagramSvg(t);
      expect(svg.startsWith("<svg"), t).toBe(true);
      expect(svg, t).not.toContain("NaN");
      expect(svg, t).not.toContain("undefined");
    }
  });

  it("tangent-slope computes f'(x0) = 2 a x0", () => {
    expect(diagramSvg("tangent-slope", { a: 1, c: -1, x0: 1 })).toContain("slope=2");
    expect(diagramSvg("tangent-slope", { a: 0.5, c: 0, x0: 3 })).toContain("slope=3");
  });

  it("rc-charge marks 1 - 1/e = 63% at t = RC", () => {
    expect(diagramSvg("rc-charge")).toContain("q(RC)/Q=63%");
  });

  it("two-lines solves x + y = 3, x - y = 1 at (2, 1)", () => {
    expect(diagramSvg("two-lines", { l1: [1, 1, 3], l2: [1, -1, 1] })).toContain("intersection=(2, 1)");
    expect(diagramSvg("two-lines", { l1: [2, 1, 7], l2: [1, -3, -7] })).toContain("intersection=(2, 3)");
    expect(() => diagramSvg("two-lines", { l1: [1, 1, 3], l2: [2, 2, 1] })).toThrow("parallel");
  });

  it("rotate-square maps e1, e2 to the columns of the rotation matrix", () => {
    expect(diagramSvg("rotate-square", { deg: 30 })).toContain("T(e1)=(0.866, 0.5) T(e2)=(-0.5, 0.866)");
    expect(diagramSvg("rotate-square", { deg: 90 })).toContain("T(e1)=(0, 1) T(e2)=(-1, 0)");
  });

  it("projectile: 45 degrees goes farthest", () => {
    expect(diagramSvg("projectile")).toContain("best=45");
    expect(diagramSvg("projectile", { angles: [20, 35, 50] })).toContain("best=50");
  });

  it("terminal-velocity reaches 1 - 1/e of v_t at one time constant", () => {
    expect(diagramSvg("terminal-velocity")).toContain("v(tau)/v_t=0.632");
  });

  it("sentence-diagram takes custom tags", () => {
    const svg = diagramSvg("sentence-diagram", { words: ["Ice", "is", "cold"], tags: ["subject", "copula", "predicate"] });
    expect(svg).toContain("copula");
    expect(svg).toContain("Ice");
  });

  it("tagged-phrase and compound-sentence render their words", () => {
    expect(diagramSvg("tagged-phrase", { rows: [{ words: ["John", "only", "studies"], hi: [1] }] })).toContain("only");
    const cs = diagramSvg("compound-sentence", { top: { s: "men", v: "reap" }, bottom: { s: "wheat", v: "grows" }, conj: "and" });
    for (const w of ["men", "reap", "wheat", "grows", "and"]) expect(cs).toContain(w);
  });
});

describe("texRows", () => {
  it("renders KaTeX html", () => {
    expect(texRows(["x^2"])).toContain("katex");
  });
});
