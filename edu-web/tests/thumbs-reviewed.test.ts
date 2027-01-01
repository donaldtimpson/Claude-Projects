import { describe, expect, it } from "vitest";
import { approvedIds, reviewDocId, reviewProblems, sha256Hex } from "@/lib/thumbs/reviewed";

const A = sha256Hex(Buffer.from("image a"));
const B = sha256Hex(Buffer.from("image b"));

describe("reviewProblems", () => {
  it("passes when every image matches the reviewed sha", () => {
    expect(reviewProblems({ v1: A, "v2-B": B }, [{ docId: "v1", videoId: "v1", sha256: A }, { docId: "v2-B", videoId: "v2", sha256: B }], "lyceum")).toEqual([]);
  });

  it("refuses an image re-rendered since the review, naming the video", () => {
    const p = reviewProblems({ v1: A }, [{ docId: "v1", videoId: "v1", sha256: B }], "lyceum");
    expect(p).toHaveLength(1);
    expect(p[0]).toMatch(/^v1: .*differs from the one reviewed/);
  });

  it("refuses an image that was never on the review page", () => {
    expect(reviewProblems({ v1: A }, [{ docId: "v9-C", videoId: "v9", sha256: A }], "ab")[0]).toMatch(/^v9: v9-C was never on the ab review page/);
  });

  it("refuses everything when the manifest is missing", () => {
    expect(reviewProblems(null, [{ docId: "v1", videoId: "v1", sha256: A }], "lyceum")[0]).toMatch(/no review manifest for batch lyceum/);
  });
});

describe("reviewDocId", () => {
  it("is the video id for lyceum and <id>-<arm> for ab", () => {
    expect(reviewDocId("abc")).toBe("abc");
    expect(reviewDocId("abc", "B")).toBe("abc-B");
  });
});

describe("approvedIds", () => {
  it("keeps only choice keep (= approve), sorted", () => {
    expect(approvedIds([{ id: "z", choice: "keep" }, { id: "y", choice: "swap" }, { id: "a", choice: "keep" }, { id: "n" }])).toEqual(["a", "z"]);
  });
});
