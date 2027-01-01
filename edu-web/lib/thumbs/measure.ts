import type { Layout } from "./spec";

export type Row = { videoId: string; impressions: number; ctr: number /* percent */ };
export type Arm = { impressions: number; ctr: number };
export type Verdict = "classroom" | "concept" | "tie";

export const MIN_GAP_PP = 0.3;
export const MIN_IMPRESSIONS = 2000;
export const RULE = "winner needs ≥0.3 pp and ≥2,000 impressions per arm";

/** Impression-weighted CTR per arm. Winner only with ≥0.3 pp gap AND ≥2,000 impressions on both arms. */
export function compareOddEven(
  rows: Row[],
  layoutOf: (id: string) => Layout | undefined,
): { classroom: Arm; concept: Arm; verdict: Verdict } {
  const acc = { classroom: { imp: 0, clicks: 0 }, concept: { imp: 0, clicks: 0 } };
  for (const r of rows) {
    const layout = layoutOf(r.videoId);
    if (layout !== "classroom" && layout !== "concept") continue;
    acc[layout].imp += r.impressions;
    acc[layout].clicks += (r.impressions * r.ctr) / 100;
  }
  const arm = (a: { imp: number; clicks: number }): Arm => ({ impressions: a.imp, ctr: a.imp > 0 ? (a.clicks / a.imp) * 100 : 0 });
  const classroom = arm(acc.classroom);
  const concept = arm(acc.concept);
  let verdict: Verdict = "tie";
  const enough = classroom.impressions >= MIN_IMPRESSIONS && concept.impressions >= MIN_IMPRESSIONS;
  const gap = classroom.ctr - concept.ctr;
  // epsilon guards float error at exactly 0.3 pp
  if (enough && Math.abs(gap) >= MIN_GAP_PP - 1e-9) verdict = gap > 0 ? "classroom" : "concept";
  return { classroom, concept, verdict };
}

function splitCsvLine(line: string): string[] {
  const out: string[] = [];
  let cur = "";
  let q = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (q) {
      if (c === '"' && line[i + 1] === '"') { cur += '"'; i++; }
      else if (c === '"') q = false;
      else cur += c;
    } else if (c === '"') q = true;
    else if (c === ",") { out.push(cur); cur = ""; }
    else cur += c;
  }
  out.push(cur);
  return out;
}

const num = (s: string | undefined): number | undefined => {
  const t = (s ?? "").replace(/[,%\s]/g, "");
  if (!/^-?\d+(\.\d+)?$/.test(t)) return undefined;
  return Number(t);
};

/** Parses a Studio Advanced-mode Content export. Columns located by header name; Total and non-numeric rows skipped. */
export function parseStudioCsv(text: string): Row[] {
  const lines = text.replace(/^﻿/, "").split(/\r?\n/).filter((l) => l.trim() !== "");
  if (lines.length === 0) throw new Error("CSV is empty");
  const header = splitCsvLine(lines[0]).map((h) => h.trim().toLowerCase());
  const need = { id: "content", imp: "impressions", ctr: "impressions click-through rate (%)" };
  const idx = { id: header.indexOf(need.id), imp: header.indexOf(need.imp), ctr: header.indexOf(need.ctr) };
  for (const k of ["id", "imp", "ctr"] as const) {
    if (idx[k] < 0) throw new Error(`CSV is missing required column "${need[k] === "content" ? "Content" : need[k] === "impressions" ? "Impressions" : "Impressions click-through rate (%)"}"`);
  }
  const rows: Row[] = [];
  for (const line of lines.slice(1)) {
    const f = splitCsvLine(line);
    const videoId = (f[idx.id] ?? "").trim();
    if (!videoId || videoId.toLowerCase() === "total") continue;
    const impressions = num(f[idx.imp]);
    const ctr = num(f[idx.ctr]);
    if (impressions === undefined || ctr === undefined) continue;
    rows.push({ videoId, impressions, ctr });
  }
  return rows;
}
