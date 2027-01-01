// Create a thumbnail-only A/B test in YouTube Studio (no Data API exists for
// experiments). Local only: drives the persistent, already-logged-in Chrome
// profile from lib/yt-studio.ts, headed.
//
// Flow: studio.youtube.com/video/<id>/edit → "Experiments" → "A/B test" (never
// "Dynamic Thumbnails") → "Thumbnail only" chip → thumbnail 1 = the video's
// current thumbnail (Studio pre-fills it; if it does not, today's
// maxresdefault/hqdefault is downloaded and uploaded) → thumbnails 2 and 3 =
// the B and C arms → screenshot of the filled dialog → "Set test" ONLY with --live.
//
// Usage (from edu-web/):
//   npx tsx scripts/thumbs/studio-ab.ts --video <id> [--arms <B.jpg> <C.jpg>] [--live | --readonly]
//   --arms defaults to scripts/thumbs/.cache/out/<id>-B.jpg and -C.jpg (render.ts --batch ab).
//
// Safety:
//   - Dry run by default: the dialog is filled (arm images may upload into the
//     unsaved dialog) but Set test is never pressed; the dialog is closed with
//     changes discarded, the edit page reloaded, and the script checks that no
//     experiment exists (the picker still offers "A/B test").
//   - Every request goes through isAllowedRequest (lib/thumbs/studio-guard.ts):
//       --readonly  `readonly` only: even the arm image uploads are aborted
//                   (used to log what the dialog sends; slots stay "Uploading…").
//       dry run     `readonly` + the pinned thumbnail upload, so the dialog fills;
//                   the experiment-creation metadata_update is always aborted.
//       --live      `create-ab`: the upload, plus a metadata_update whose body is
//                   only a thumbnail-only initializeExperiment for THIS video.
//     Titles, descriptions, visibility, edit_video etc. are aborted in every mode.
//   - Every youtubei / upload request is logged (method, path, status, body
//     key shape; no values, no headers, no cookies) to
//     scripts/thumbs/.cache/studio/<id>-<stamp>-requests.jsonl.
//   - Refuses to start if another Chrome is using .yt-profile.
//   - Stops (exit 3) on a Google login/challenge page — re-auth with
//     `npx tsx scripts/yt-community-auth.ts`.
//   - Any missing element → dumpDebug + exit 1.

import fs from "node:fs";
import path from "node:path";
import { execSync } from "node:child_process";
import type { Locator, Page, Request, Route } from "playwright";
import { dumpDebug, jitter, launchStudio, need, PROFILE_DIR } from "../../lib/yt-studio";
import { experimentBodyProblems, isAllowedRequest, isExperimentCreate, isThumbnailUpload, uploadIdOf } from "../../lib/thumbs/studio-guard";

const EDU_WEB = path.resolve(__dirname, "../..");
const CACHE = path.join(EDU_WEB, "scripts", "thumbs", ".cache");
const STUDIO_CACHE = path.join(CACHE, "studio");
const OUT_DIR = path.join(CACHE, "out");

class LoginRequired extends Error {}

const arg = (name: string) => {
  const i = process.argv.indexOf(name);
  return i >= 0 ? process.argv[i + 1] : undefined;
};
const shown = (p: string) => path.relative(EDU_WEB, p);
/** Query parameter NAMES only (values may identify the account or upload). */
const queryKeys = (u: string) => { try { return [...new URL(u).searchParams.keys()]; } catch { return []; } };

function profileInUse(): boolean {
  let real = PROFILE_DIR;
  try { real = fs.realpathSync(PROFILE_DIR); } catch {}
  try {
    const out = execSync("ps ax -o command", { encoding: "utf8" });
    return out.split("\n").some((l) => /chrome/i.test(l) && (l.includes(PROFILE_DIR) || l.includes(real)));
  } catch {
    return false;
  }
}

async function checkLogin(page: Page) {
  const url = page.url();
  if (/accounts\.google\.com|\/signin|challenge|ServiceLogin/i.test(url)) throw new LoginRequired(`Google login/challenge at ${url}`);
  const txt = await page.locator("body").innerText({ timeout: 3000 }).catch(() => "");
  if (/Verify it.s you|Confirm it.s you|unusual activity/i.test(txt)) throw new LoginRequired("Google verification prompt");
}

/** Key structure of a JSON request body, values replaced by their type; `context` dropped. */
function bodyShape(r: Request): unknown {
  const d = r.postData();
  if (!d) return null;
  try { return keysOf(JSON.parse(d), 4); } catch { return `<${d.length} bytes, not json>`; }
}
function keysOf(v: unknown, depth: number): unknown {
  if (Array.isArray(v)) return depth > 0 && v.length ? [keysOf(v[0], depth - 1)] : "[]";
  if (v && typeof v === "object") {
    if (depth <= 0) return "{…}";
    const o: Record<string, unknown> = {};
    for (const [k, x] of Object.entries(v)) if (k !== "context") o[k] = keysOf(x, depth - 1);
    return o;
  }
  return typeof v;
}

async function downloadCurrent(video: string): Promise<string> {
  for (const name of ["maxresdefault", "hqdefault"]) {
    const res = await fetch(`https://i.ytimg.com/vi/${video}/${name}.jpg`);
    if (!res.ok) continue;
    const file = path.join(STUDIO_CACHE, `${video}-current.jpg`);
    fs.writeFileSync(file, Buffer.from(await res.arrayBuffer()));
    return file;
  }
  throw new Error(`could not download the current thumbnail of ${video}`);
}

const dialogOf = (page: Page) => page.locator('tp-yt-paper-dialog[aria-label="Experiments"]');

async function isOn(el: Locator, attr: string): Promise<boolean> {
  return (await el.getAttribute(attr).catch(() => null)) === "true";
}

async function openPicker(page: Page): Promise<Locator> {
  const exp = await need(page, page.getByRole("button", { name: /^Experiments$/ }), "Experiments button", 30000);
  await exp.click();
  await jitter(1500, 2500);
  const dlg = dialogOf(page);
  await need(page, dlg, "Experiments dialog");
  return dlg;
}

/** Thumbnail slot i (0-based) is filled when its preview image is showing. */
async function slotFilled(slot: Locator): Promise<boolean> {
  const img = slot.locator("#preview-button img");
  if (!(await img.isVisible().catch(() => false))) return false;
  if (!(await img.getAttribute("src").catch(() => ""))) return false;
  return !(await slot.getByText("Uploading…").isVisible().catch(() => false));
}

async function fillDialog(page: Page, video: string, arms: [string, string], uploadsBlocked: boolean): Promise<Locator> {
  const dlg = await openPicker(page);
  // Never the Dynamic Thumbnails card: select the A/B card by its own id.
  const ab = await need(page, dlg.locator("#select-ab-test-button"), "A/B test Select button");
  await ab.click();
  await jitter(2000, 3000);
  await need(page, dlg.getByText("A/B test", { exact: true }), "A/B test heading");

  const chip = await need(page, dlg.locator("ytcp-chip#chip-1"), "Thumbnail only chip");
  if ((await chip.innerText()).trim() !== "Thumbnail only") throw new Error(`chip-1 is "${await chip.innerText()}", expected "Thumbnail only"`);
  await chip.click();
  await jitter(1500, 2500);
  if (!(await isOn(chip, "aria-checked"))) { await dumpDebug(page, "ab-chip-not-checked"); throw new Error("Thumbnail only chip did not select"); }
  if (await dlg.locator('[role=textbox][aria-label^="Add title"]').first().isVisible().catch(() => false)) {
    await dumpDebug(page, "ab-title-fields-visible");
    throw new Error("title fields still visible after choosing Thumbnail only");
  }

  const slots = dlg.locator("ytcp-thumbnail-uploader");
  await need(page, slots.nth(2), "third thumbnail slot");
  const n = await slots.count();
  if (n !== 3) throw new Error(`expected 3 thumbnail slots, found ${n}`);

  if (!(await slotFilled(slots.nth(0)))) {
    const current = await downloadCurrent(video);
    console.log(`slot 1 empty: uploading the current thumbnail (${shown(current)})`);
    await slots.nth(0).locator("input#file-loader").setInputFiles(current);
    await jitter(2000, 3000);
  } else {
    console.log("slot 1: Studio pre-filled the current thumbnail");
  }
  for (const [i, file] of arms.entries()) {
    await slots.nth(i + 1).locator("input#file-loader").setInputFiles(file);
    await jitter(2500, 4000);
  }
  if (uploadsBlocked) {
    console.log("--readonly: arm uploads are blocked, so slots 2-3 stay \"Uploading…\"");
    await jitter(3000, 4000);
    return dlg;
  }
  for (let i = 0; i < 3; i++) {
    let ok = false;
    for (let t = 0; t < 60 && !ok; t++) { ok = await slotFilled(slots.nth(i)); if (!ok) await page.waitForTimeout(500); }
    if (!ok) { await dumpDebug(page, `ab-slot-${i + 1}-empty`); throw new Error(`thumbnail ${i + 1} did not fill`); }
  }
  await jitter(1500, 2500);
  return dlg;
}

/** Close the unsaved dialog, discarding, and confirm on a fresh page that no experiment exists. */
async function discardAndVerify(page: Page, video: string): Promise<void> {
  const dlg = dialogOf(page);
  await dlg.locator('ytcp-icon-button[aria-label="Close"]').first().click();
  await jitter(1500, 2500);
  const discard = page.getByRole("button", { name: /^Discard/ });
  if (await discard.first().isVisible().catch(() => false)) {
    console.log("discard prompt: discarding");
    await discard.first().click();
    await jitter(1500, 2500);
  }
  if (await dlg.isVisible().catch(() => false)) { await dumpDebug(page, "ab-dialog-still-open"); throw new Error("Experiments dialog did not close"); }
  const save = page.locator("ytcp-button#save").first();
  if (await save.isVisible().catch(() => false)) {
    const disabled = await isOn(save, "aria-disabled");
    console.log(`details Save after discard: ${disabled ? "disabled (nothing staged)" : "ENABLED"}`);
    if (!disabled) { await dumpDebug(page, "ab-save-enabled-after-discard"); throw new Error("the Details page has unsaved changes after discarding; not reloading — check Studio"); }
  }

  await page.goto(`https://studio.youtube.com/video/${video}/edit`, { waitUntil: "domcontentloaded" });
  await page.waitForTimeout(8000);
  await checkLogin(page);
  const picker = await openPicker(page);
  const offered = await picker.locator("#select-ab-test-button").isVisible().catch(() => false);
  await page.screenshot({ path: path.join(STUDIO_CACHE, `${video}-after-discard-${Date.now()}.png`) });
  if (!offered) throw new Error("after discard the picker no longer offers A/B test: an experiment may exist — check Studio");
  await picker.locator('ytcp-icon-button[aria-label="Close"]').first().click();
  await jitter(800, 1500);
  console.log("verified: reloaded edit page still offers a new A/B test (no experiment exists)");
}

async function main() {
  const video = arg("--video");
  if (!video || !/^[\w-]{11}$/.test(video)) throw new Error("usage: studio-ab.ts --video <id> [--arms <B.jpg> <C.jpg>] [--live | --readonly]");
  const live = process.argv.includes("--live");
  const readonly = process.argv.includes("--readonly");
  if (live && readonly) throw new Error("--live and --readonly are exclusive");
  const ai = process.argv.indexOf("--arms");
  const arms: [string, string] = ai >= 0
    ? [path.resolve(process.argv[ai + 1] ?? ""), path.resolve(process.argv[ai + 2] ?? "")]
    : [path.join(OUT_DIR, `${video}-B.jpg`), path.join(OUT_DIR, `${video}-C.jpg`)];
  for (const f of arms) {
    if (!fs.existsSync(f) || !/\.(jpe?g|png)$/i.test(f)) throw new Error(`arm image missing or not jpg/png: ${f}`);
    if (fs.statSync(f).size >= 2 * 1024 * 1024) throw new Error(`arm image ≥ 2 MB: ${f}`);
  }
  if (profileInUse()) throw new Error("another Chrome is using .yt-profile; close it first (one Studio process at a time)");

  const modeName = live ? "create-ab" : readonly ? "readonly" : "readonly+thumbnail-upload";
  // upload_ids handed out by studiothumbnail init responses; only those data legs may go.
  const issuedUploads = new Set<string>();
  const thumbnailUpload = (url: string) => {
    if (isThumbnailUpload(url)) return true;
    const id = uploadIdOf(url);
    return Boolean(id && issuedUploads.has(id));
  };
  const allowed = (url: string, method: string, body: string | null): boolean => {
    if (isAllowedRequest(url, method, "readonly")) return true;
    if (readonly) return false;
    if (thumbnailUpload(url)) return true;
    return live && isExperimentCreate(url) && isAllowedRequest(url, method, "create-ab", body) && experimentBodyProblems(body, video).length === 0;
  };
  fs.mkdirSync(STUDIO_CACHE, { recursive: true });
  const stamp = new Date().toISOString().replace(/[:.]/g, "-");
  const logFile = path.join(STUDIO_CACHE, `${video}-${stamp}-requests.jsonl`);
  const logReq = (o: object) => fs.appendFileSync(logFile, JSON.stringify({ t: new Date().toISOString(), ...o }) + "\n");
  const blocked: string[] = [];
  let created: { status: number; body: string } | null = null;

  console.log(`${live ? "LIVE" : "dry run"} · ${video} · guard=${modeName}`);
  const ctx = await launchStudio();
  const page = ctx.pages()[0] ?? (await ctx.newPage());
  await page.route("**/*", (route: Route) => {
    const r = route.request();
    if (allowed(r.url(), r.method(), r.postData())) return route.continue();
    const url = r.url().split("?")[0];
    const why = isExperimentCreate(url) ? experimentBodyProblems(r.postData(), video).join("; ") : "";
    blocked.push(`${r.method()} ${url}${why ? ` (${why})` : ""}`);
    console.log(`BLOCKED ${r.method()} ${url}${why ? ` (${why})` : ""}`);
    logReq({ blocked: true, method: r.method(), url, query: queryKeys(r.url()), body: bodyShape(r), why: why || undefined });
    return route.abort();
  });
  page.on("response", (resp) => {
    if (!isThumbnailUpload(resp.url())) return;
    const next = resp.headers()["x-goog-upload-url"];
    const id = next ? uploadIdOf(next) : null;
    if (id) issuedUploads.add(id);
  });
  page.on("requestfinished", async (r: Request) => {
    const u = r.url();
    if (!/youtubei\/v1\/|upload\.youtube\.com|\/upload\//.test(u)) return;
    const resp = await r.response().catch(() => null);
    logReq({ method: r.method(), url: u.split("?")[0], query: queryKeys(u), status: resp?.status(), body: bodyShape(r) });
    if (live && isExperimentCreate(u) && resp) created = { status: resp.status(), body: await resp.text().catch(() => "") };
  });

  let exit = 0;
  try {
    await page.goto(`https://studio.youtube.com/video/${video}/edit`, { waitUntil: "domcontentloaded" });
    await page.waitForTimeout(8000);
    await checkLogin(page);
    const dlg = await fillDialog(page, video, arms, readonly);
    const shot = path.join(STUDIO_CACHE, `${video}-ab-${live ? "live" : "dry"}-${stamp}.png`);
    await page.screenshot({ path: shot });
    console.log(`filled dialog: ${shown(shot)}`);

    const setTest = dlg.locator("ytcp-button#set-test-button");
    if (live) {
      await need(page, setTest, "Set test button");
      if (await isOn(setTest, "aria-disabled")) { await dumpDebug(page, "ab-set-test-disabled"); throw new Error("Set test is disabled"); }
      await setTest.click();
      for (let i = 0; i < 16 && !created && !blocked.length; i++) await page.waitForTimeout(500);
      // Studio's JS builds the experiment into the Details form's metadata_update;
      // if Set test only staged it, the page's own Save sends it (guarded).
      const pageSave = page.locator("ytcp-button#save").first();
      if (!created && !blocked.length && (await pageSave.isVisible().catch(() => false)) && !(await isOn(pageSave, "aria-disabled"))) {
        console.log("Set test staged the experiment; pressing the Details Save");
        await pageSave.click();
      }
      for (let i = 0; i < 60 && !created && !blocked.length; i++) await page.waitForTimeout(500);
      if (blocked.length) throw new Error(`guard blocked: ${blocked.join(", ")}`);
      const res = created as { status: number; body: string } | null;
      if (!res) throw new Error("no experiment-creation response seen");
      if (res.status !== 200 || /"error"/.test(res.body)) throw new Error(`experiment creation returned ${res.status}: ${res.body.slice(0, 300)}`);
      await jitter(3000, 4000);
      await page.screenshot({ path: path.join(STUDIO_CACHE, `${video}-ab-live-after-${stamp}.png`) });
      console.log("A/B test created");
    } else {
      console.log(`Set test ${(await isOn(setTest, "aria-disabled")) ? "disabled" : "enabled"}; not pressed (dry run)`);
      await discardAndVerify(page, video);
      if (blocked.length) {
        console.log(`guard blocked ${blocked.length} request(s) during the dry run (see ${shown(logFile)})`);
        // A blocked metadata_update means the UI tried to commit something: report it loudly.
        if (blocked.some((b) => /metadata_update|experiment/i.test(b.split(" (")[0]))) { console.error("a save/experiment request was attempted during a dry run (blocked)"); exit = 2; }
      }
    }
  } catch (e) {
    if (e instanceof LoginRequired) {
      console.error(`${e.message} — re-auth with: npx tsx scripts/yt-community-auth.ts`);
      exit = 3;
    } else {
      console.error((e as Error).message);
      await dumpDebug(page, "studio-ab-error");
      exit = 1;
      if (!live && (await dialogOf(page).isVisible().catch(() => false))) {
        await discardAndVerify(page, video).catch((err) => console.error(`discard/verify after the error failed: ${(err as Error).message} — check Studio`));
      }
    }
  } finally {
    console.log(`requests: ${shown(logFile)}`);
    await ctx.close().catch(() => {});
  }
  process.exit(exit);
}

main().catch((e) => {
  console.error((e as Error).message);
  process.exit(1);
});
