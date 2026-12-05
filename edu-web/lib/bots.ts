// Crawlers the site turns away. Every crawled page can wake the Neon database,
// which bills for every minute it is awake (see CLAUDE.md, "Database cost"), and
// these bots re-crawl constantly while sending no students. Search engines that
// do send students (Googlebot, Bingbot, DuckDuckBot…) are deliberately absent.
//
// One list feeds both robots.txt (app/robots.ts, the polite request) and the
// proxy (proxy.ts, a hard 403 for bots that ignore it or aren't listed there yet).
export const BLOCKED_BOTS = [
  "GPTBot",
  "ChatGPT-User",
  "OAI-SearchBot",
  "ClaudeBot",
  "Claude-Web",
  "anthropic-ai",
  "CCBot",
  "Google-Extended",
  "Applebot-Extended",
  "PerplexityBot",
  "Bytespider",
  "Amazonbot",
  "meta-externalagent",
  "meta-externalfetcher",
  // Meta's search crawler; 147 of 605 requests in a 6-hour sample (Dec 2026).
  "meta-webindexer",
  "FacebookBot",
  "Diffbot",
  "cohere-ai",
  "ImagesiftBot",
  "Omgilibot",
  "Timpibot",
  "AhrefsBot",
  "SemrushBot",
  "MJ12bot",
  "DotBot",
  "BLEXBot",
  "DataForSeoBot",
  "PetalBot",
  "YandexBot",
];

const BLOCKED_PATTERN = new RegExp(
  BLOCKED_BOTS.map((b) => b.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("|"),
  "i",
);

/** True when a User-Agent header names one of the blocked crawlers. */
export function isBlockedBot(userAgent: string | null | undefined): boolean {
  return !!userAgent && BLOCKED_PATTERN.test(userAgent);
}
