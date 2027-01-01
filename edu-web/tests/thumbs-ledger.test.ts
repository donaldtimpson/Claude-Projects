import { describe, expect, it } from "vitest";
import { isQuotaError, planUploads, remainingToday, runUploads, uploadsToday, type LedgerEntry, type UploadItem } from "@/lib/thumbs/ledger";

const r = (videoId: string, sha256: string) => ({ videoId, file: `/out/${videoId}.jpg`, sha256 });
const entry = (videoId: string, sha256: string, uploadedAt = "2027-01-02T00:00:00Z"): LedgerEntry => ({
  videoId, sha256, layout: "concept", batch: "lyceum", uploadedAt,
});

describe("planUploads", () => {
  const rendered = [r("a", "s1"), r("b", "s2"), r("c", "s3")];
  const all = new Set(["a", "b", "c"]);

  it("skips an id whose latest ledger sha equals the rendered sha", () => {
    expect(planUploads(rendered, all, [entry("a", "s1")], 80).map((x) => x.videoId)).toEqual(["b", "c"]);
  });
  it("includes a re-rendered id (new sha)", () => {
    expect(planUploads(rendered, all, [entry("a", "old")], 80).map((x) => x.videoId)).toContain("a");
  });
  it("compares against the latest entry, not any entry", () => {
    const ledger = [entry("a", "s1", "2027-01-02T00:00:00Z"), entry("a", "s9", "2027-01-03T00:00:00Z")];
    expect(planUploads(rendered, all, ledger, 80).map((x) => x.videoId)).toContain("a");
  });
  it("excludes unapproved ids", () => {
    expect(planUploads(rendered, new Set(["b"]), [], 80).map((x) => x.videoId)).toEqual(["b"]);
  });
  it("respects the cap", () => {
    expect(planUploads(rendered, all, [], 2).map((x) => x.videoId)).toEqual(["a", "b"]);
  });
});

describe("isQuotaError", () => {
  it("is true for 403 quotaExceeded or dailyLimitExceeded", () => {
    expect(isQuotaError(403, '{"error":{"errors":[{"reason":"quotaExceeded"}]}}')).toBe(true);
    expect(isQuotaError(403, '{"error":{"errors":[{"reason":"dailyLimitExceeded"}]}}')).toBe(true);
  });
  it("is false otherwise", () => {
    expect(isQuotaError(500, "")).toBe(false);
    expect(isQuotaError(403, '{"error":{"errors":[{"reason":"forbidden"}]}}')).toBe(false);
    expect(isQuotaError(200, "quotaExceeded")).toBe(false);
  });
});

describe("runUploads", () => {
  const items: UploadItem[] = ["a", "b", "c"].map((id) => ({ ...r(id, "s" + id), layout: "concept", batch: "lyceum" }));
  const base = () => {
    const ledger: LedgerEntry[] = [];
    return {
      ledger,
      calls: [] as { url: string; init: RequestInit }[],
      deps: {
        now: () => new Date("2027-01-02T10:00:00Z"),
        appendLedger: (e: LedgerEntry) => void ledger.push(e),
        readFile: () => Buffer.from("jpeg"),
        getToken: async () => "tok",
      },
    };
  };

  it("uploads each item and appends a ledger entry after each 200", async () => {
    const { ledger, calls, deps } = base();
    const fetch = async (url: string, init: RequestInit) => (calls.push({ url, init }), new Response("{}", { status: 200 }));
    const res = await runUploads(items, { ...deps, fetch });
    expect(res.uploaded).toBe(3);
    expect(ledger.map((e) => e.videoId)).toEqual(["a", "b", "c"]);
    expect(ledger[0]).toEqual({ videoId: "a", sha256: "sa", layout: "concept", batch: "lyceum", uploadedAt: "2027-01-02T10:00:00.000Z" });
    expect(calls[0].url).toBe("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=a");
    expect((calls[0].init.headers as Record<string, string>)["Content-Type"]).toBe("image/jpeg");
  });

  it("upload stops on quota error", async () => {
    const { ledger, deps } = base();
    let n = 0;
    const fetch = async () =>
      ++n === 2
        ? new Response('{"error":{"errors":[{"reason":"quotaExceeded"}]}}', { status: 403 })
        : new Response("{}", { status: 200 });
    const res = await runUploads(items, { ...deps, fetch });
    expect(n).toBe(2);
    expect(ledger).toHaveLength(1);
    expect(res.quotaStopped).toBe(true);
  });

  it("does not ledger a failed upload and keeps going on other errors", async () => {
    const { ledger, deps } = base();
    let n = 0;
    const fetch = async () => (++n === 1 ? new Response("boom", { status: 500 }) : new Response("{}", { status: 200 }));
    const res = await runUploads(items, { ...deps, fetch });
    expect(res.failed).toEqual(["a"]);
    expect(ledger.map((e) => e.videoId)).toEqual(["b", "c"]);
  });
});

describe("daily cap", () => {
  const now = new Date(2027, 0, 5, 12, 0, 0);
  const at = (h: number, dayOffset = 0) => new Date(2027, 0, 5 + dayOffset, h).toISOString();
  it("does not count yesterday's entries", () => {
    const ledger = [entry("a", "s", at(23, -1)), entry("b", "s", at(1, -1))];
    expect(uploadsToday(ledger, now)).toBe(0);
    expect(remainingToday(80, ledger, now)).toBe(80);
  });
  it("reduces the cap by today's entries across batches", () => {
    const ledger = [entry("a", "s", at(1)), { ...entry("b", "s", at(9)), batch: "new" }, entry("c", "s", at(9, -1))];
    expect(remainingToday(80, ledger, now)).toBe(78);
  });
  it("plans nothing once the cap is used", () => {
    const ledger = Array.from({ length: 80 }, (_, i) => entry("v" + i, "s", at(8)));
    const left = remainingToday(80, ledger, now);
    expect(left).toBe(0);
    expect(planUploads([r("z", "s1")], new Set(["z"]), ledger, left)).toEqual([]);
    expect(remainingToday(80, [...ledger, entry("x", "s", at(9))], now)).toBe(0);
  });
});
