import type { MetadataRoute } from "next";

// Every crawled page used to be a database query, and the Neon free plan bills
// for the time the database is awake. Search engines may index the catalog;
// AI-training and SEO-tool crawlers (which re-crawl constantly and send no
// students) are turned away, and nobody crawls the per-user or query pages.
const BLOCKED_BOTS = [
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

export default function robots(): MetadataRoute.Robots {
  return {
    rules: [
      { userAgent: BLOCKED_BOTS, disallow: "/" },
      {
        userAgent: "*",
        allow: "/",
        disallow: [
          "/admin",
          "/api/",
          "/auth/",
          "/dashboard",
          "/review",
          "/search",
          "/leaderboard",
          "/courses/*/test",
          "/courses/*/review",
        ],
        crawlDelay: 10,
      },
    ],
  };
}
