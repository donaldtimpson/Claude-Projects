import type { MetadataRoute } from "next";
import { BLOCKED_BOTS } from "@/lib/bots";

// Every crawled page can wake the database, and the Neon free plan bills for the
// time it is awake. Search engines may index the catalog; AI-training and
// SEO-tool crawlers (lib/bots.ts) are turned away — here politely, and with a
// hard 403 in proxy.ts — and nobody crawls the per-user, query, or print pages.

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
          "/account",
          "/review",
          "/search",
          "/leaderboard",
          "/courses/*/test",
          "/courses/*/review",
          // Print views duplicate the lecture and problem-set pages.
          "/courses/*/*/notes",
          "/courses/*/problems/*/print",
          "/worksheets",
        ],
        crawlDelay: 10,
      },
    ],
  };
}
