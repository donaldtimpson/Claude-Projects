import { execSync } from "node:child_process";
import fs from "node:fs";
import { launchStudio, PROFILE_DIR } from "../../lib/yt-studio";

// Cookies from the logged-in Studio profile (.yt-profile), so yt-dlp can fetch a
// private / scheduled upload. yt-dlp's own --cookies-from-browser cannot read this
// profile: Playwright launches Chrome with --use-mock-keychain, and yt-dlp then
// waits forever on the real macOS keychain. So Chrome itself decrypts them: a
// headless persistent context on the profile (no page is loaded), ctx.cookies(),
// written as a Netscape cookies.txt (mode 0600) under the git-ignored cache.
// The caller deletes the file as soon as the download is done. Never printed.

const DOMAINS = /(^|\.)(youtube\.com|google\.com)$/;

/** Is a Chrome already running on .yt-profile (by its symlinked or real path)? */
export function profileInUse(): boolean {
  const paths = [PROFILE_DIR];
  try {
    paths.push(fs.realpathSync(PROFILE_DIR));
  } catch {
    /* no profile yet */
  }
  try {
    const out = execSync("ps ax -o command", { encoding: "utf8" });
    return out.split("\n").some((l) => /chrome/i.test(l) && paths.some((p) => l.includes(p)));
  } catch {
    return false;
  }
}

/** Writes youtube.com / google.com cookies to `file` (0600). Throws if the profile is busy. */
export async function exportCookies(file: string): Promise<number> {
  if (profileInUse()) throw new Error("another Chrome is using .yt-profile (a Studio script is running); try again when it finishes");
  const ctx = await launchStudio({ headless: true });
  try {
    const cookies = (await ctx.cookies()).filter((c) => DOMAINS.test(c.domain.replace(/^\./, "")) || DOMAINS.test(c.domain));
    const lines = ["# Netscape HTTP Cookie File"];
    for (const c of cookies) {
      const sub = c.domain.startsWith(".") ? "TRUE" : "FALSE";
      const exp = c.expires > 0 ? Math.floor(c.expires) : 0;
      lines.push([c.domain, sub, c.path, c.secure ? "TRUE" : "FALSE", exp, c.name, c.value].join("\t"));
    }
    fs.writeFileSync(file, lines.join("\n") + "\n", { mode: 0o600 });
    return cookies.length;
  } finally {
    await ctx.close();
  }
}
