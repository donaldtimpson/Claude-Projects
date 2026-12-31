/** Core types for the YouTube thumbnail engine. */

export type CourseKey =
  | "phys1"
  | "phys2"
  | "linalg"
  | "grammar"
  | "topology"
  | "calc1"
  | "discrete"
  | "logic"
  | "computation"
  | "realanalysis"
  | "geometry"
  | "algebra"
  | "philosophy"
  | "rome"
  | "standalone";

export type Layout = "classroom" | "concept" | "art" | "face";

export type ThumbSpec = {
  videoId: string;
  course: CourseKey;
  lecture: number | null;
  layout: Layout;
  /** Up to 4 words naming the topic; must not just repeat the title. */
  hook: string;
  /** Chapter timestamp the hook comes from: "m:ss" or "h:mm:ss". */
  hookChapter: string;
  /** The hook's chapter starts after 10:00 (acknowledged). */
  late?: boolean;
  frame?: string;
  cutout?: string;
  diagram?: { type: string; params?: Record<string, unknown> };
  tex?: string[];
  art?: string;
  /** Focal point of the art, 0-1 x,y. */
  artFocus?: [number, number];
  caption?: string;
  batch: "lyceum" | "ab" | "new";
  arm?: "B" | "C";
};
