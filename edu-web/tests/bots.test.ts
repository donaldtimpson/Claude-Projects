import { describe, expect, it } from "vitest";
import { isBlockedBot } from "@/lib/bots";

describe("isBlockedBot", () => {
  it("blocks Meta's search crawler (the Dec 2026 database-cost culprit)", () => {
    expect(isBlockedBot("meta-webindexer/1.1 (+https://developers.facebook.com/docs/sharing/webmasters/crawler)")).toBe(true);
  });

  it("matches listed bots case-insensitively anywhere in the UA", () => {
    expect(isBlockedBot("Mozilla/5.0 AppleWebKit/537.36 (KHTML, like Gecko; compatible; GPTBot/1.2; +https://openai.com/gptbot)")).toBe(true);
    expect(isBlockedBot("mozilla/5.0 (compatible; ahrefsbot/7.0)")).toBe(true);
  });

  it("lets students and student-sending search engines through", () => {
    expect(isBlockedBot("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 Version/18.0 Safari/605.1.15")).toBe(false);
    expect(isBlockedBot("Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)")).toBe(false);
    expect(isBlockedBot("Mozilla/5.0 (compatible; bingbot/2.0; +http://www.bing.com/bingbot.htm)")).toBe(false);
    // Link previews when someone shares a lecture on Facebook/Messenger.
    expect(isBlockedBot("facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")).toBe(false);
  });

  it("treats a missing UA as a person", () => {
    expect(isBlockedBot(null)).toBe(false);
    expect(isBlockedBot("")).toBe(false);
  });
});
