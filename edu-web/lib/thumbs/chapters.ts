export type Chapter = { t: number; label: string };

const LINE = /^\s*(?:(\d+):)?(\d{1,2}):(\d{2})\s+(\S.*?)\s*$/;

/**
 * Parses chapter lines ("m:ss Label" / "h:mm:ss Label") out of text — either a
 * scripts/chapters/*.txt file or a full YouTube description. Every line that
 * does not start with a timestamp is ignored.
 */
export function parseChapters(text: string): Chapter[] {
  const out: Chapter[] = [];
  for (const line of text.split(/\r?\n/)) {
    const m = LINE.exec(line);
    if (!m) continue;
    const [, h, mm, ss, label] = m;
    out.push({ t: (h ? Number(h) * 3600 : 0) + Number(mm) * 60 + Number(ss), label });
  }
  return out;
}

/** Seconds for a "m:ss" / "h:mm:ss" timestamp, or null if malformed. */
export function timestampToSeconds(ts: string): number | null {
  const m = /^(?:(\d+):)?(\d{1,2}):(\d{2})$/.exec(ts.trim());
  if (!m) return null;
  return (m[1] ? Number(m[1]) * 3600 : 0) + Number(m[2]) * 60 + Number(m[3]);
}
