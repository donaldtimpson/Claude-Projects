import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // The mobile asset route reads these from disk; ship them with its function.
  outputFileTracingIncludes: {
    "/api/mobile/v1/asset/[...path]": ["./public/categories/*.png", "./public/flags/*.png"],
  },
  // The /jr pages became /apps (Dec 2026). The old URLs are printed in live App
  // Store listings (support and privacy links), so they must keep resolving.
  async redirects() {
    return [
      { source: "/jr", destination: "/apps", permanent: true },
      { source: "/jr/sound-it-out", destination: "/apps/sound-it-out", permanent: true },
      { source: "/jr/sound-it-out/privacy", destination: "/apps/sound-it-out/privacy", permanent: true },
      { source: "/jr/ludus", destination: "/apps/ludus", permanent: true },
      { source: "/jr/ludus/privacy", destination: "/apps/ludus/privacy", permanent: true },
    ];
  },
  images: {
    // Serve images directly instead of through Vercel's image optimizer. The
    // catalog is almost entirely YouTube thumbnails, which are already
    // CDN-optimized; routing them through the optimizer wasted quota and
    // started returning HTTP 402, blanking every image (the logo included).
    unoptimized: true,
    remotePatterns: [
      { protocol: "https", hostname: "i.ytimg.com" },
      { protocol: "https", hostname: "img.youtube.com" },
    ],
  },
};

export default nextConfig;
