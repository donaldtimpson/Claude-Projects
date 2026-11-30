import { describe, it, expect, vi } from "vitest";

// Stand-in for Next's data cache: stores results the way it does (as JSON), so
// the test catches anything that wouldn't survive serialization.
vi.mock("next/cache", () => {
  const store = new Map<string, string>();
  return {
    revalidateTag: () => {
      throw new Error("outside a request");
    },
    unstable_cache:
      <A extends unknown[]>(fn: (...args: A) => Promise<unknown>, keyParts: string[]) =>
      async (...args: A) => {
        const key = JSON.stringify([keyParts, args]);
        if (!store.has(key)) store.set(key, JSON.stringify(await fn(...args)));
        return JSON.parse(store.get(key)!);
      },
  };
});

import { bustCatalog, cachedCatalog } from "@/lib/cache";

describe("cachedCatalog", () => {
  it("serves repeat calls from the cache with Dates intact", async () => {
    const at = new Date("2026-11-30T15:00:00Z");
    const load = vi.fn(async (id: string) => ({ id, publishedAt: at, videos: [{ watchedAt: at, n: null }] }));
    const get = cachedCatalog("test", load);

    const first = await get("a");
    const second = await get("a");

    expect(load).toHaveBeenCalledTimes(1);
    expect(second.publishedAt).toBeInstanceOf(Date);
    expect(second.publishedAt.getTime()).toBe(at.getTime());
    expect(second.videos[0].watchedAt).toBeInstanceOf(Date);
    expect(second).toEqual(first);
  });

  it("keys on arguments", async () => {
    const load = vi.fn(async (id: string) => id);
    const get = cachedCatalog("by-arg", load);
    expect(await get("x")).toBe("x");
    expect(await get("y")).toBe("y");
    expect(load).toHaveBeenCalledTimes(2);
  });

  it("bustCatalog is a no-op outside a request", () => {
    expect(() => bustCatalog()).not.toThrow();
  });
});
