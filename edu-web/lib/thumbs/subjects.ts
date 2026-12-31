import type { CourseKey } from "./spec";

/** Chip text and one fixed colour per course. */
export const SUBJECTS: Record<CourseKey, { chip: string; color: string }> = {
  phys1: { chip: "PHYSICS I", color: "#2f80ed" },
  phys2: { chip: "PHYSICS II", color: "#f2994a" },
  linalg: { chip: "LINEAR ALGEBRA", color: "#9b51e0" },
  grammar: { chip: "GRAMMAR", color: "#27ae60" },
  topology: { chip: "TOPOLOGY", color: "#eb5757" },
  calc1: { chip: "CALCULUS", color: "#f2c94c" },
  discrete: { chip: "DISCRETE MATH", color: "#00a5a8" },
  logic: { chip: "LOGIC", color: "#56ccf2" },
  computation: { chip: "COMPUTATION", color: "#6fcf97" },
  realanalysis: { chip: "REAL ANALYSIS", color: "#bb6bd9" },
  geometry: { chip: "GEOMETRY", color: "#e17055" },
  algebra: { chip: "ALGEBRA", color: "#fd79a8" },
  philosophy: { chip: "PHILOSOPHY", color: "#b08d57" },
  rome: { chip: "ROME", color: "#c0392b" },
  standalone: { chip: "LYCEUM", color: "#7f8c8d" },
};

// Order matters: "linear algebra" before "algebra", "physics ii" before "physics i".
const RULES: [RegExp, CourseKey][] = [
  [/\bphysics ii\b/, "phys2"],
  [/\bphysics(?: i\b|$|\s*\()/, "phys1"],
  [/\blinear algebra\b/, "linalg"],
  [/\bgrammar\b/, "grammar"],
  [/\btopology\b/, "topology"],
  [/\bcalculus\b/, "calc1"],
  [/\bdiscrete\b/, "discrete"],
  [/\blogic\b/, "logic"],
  [/\bcomputation\b/, "computation"],
  [/\breal analysis\b/, "realanalysis"],
  [/\bgeometry\b/, "geometry"],
  [/\balgebra\b/, "algebra"],
  [/\brome\b/, "rome"],
  [/\bphilosophy\b/, "philosophy"],
];

/** Maps a DB / YouTube course title to its CourseKey, or null if unknown. */
export function courseKeyFor(courseTitle: string): CourseKey | null {
  const t = courseTitle.toLowerCase();
  for (const [re, key] of RULES) if (re.test(t)) return key;
  return null;
}
