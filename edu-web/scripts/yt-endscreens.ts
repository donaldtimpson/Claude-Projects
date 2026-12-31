// Add a standard END SCREEN to every public lecture by driving YouTube Studio's
// video editor (there is no Data API for end screens). Local only — uses the
// persistent, already-logged-in Chrome profile from lib/yt-studio.ts.
//
// Standard end screen = Studio's "1 video, 1 subscribe" template (video bottom-left,
// subscribe right, last 20 s), with the video element set to a SPECIFIC video:
//   - the next public lecture in the course's site order, or
//   - for a course's last lecture, the first lecture of the natural next course
//     (CourseLink graph; see lib/endscreen-plan.ts).
//
// Usage (from edu-web/):
//   npx tsx --env-file=.env scripts/yt-endscreens.ts --plan              # (re)build plan.json only
//   npx tsx --env-file=.env scripts/yt-endscreens.ts --video <ytId>      # one video
//   npx tsx --env-file=.env scripts/yt-endscreens.ts --all [--limit N]   # everything not yet done
//   npx tsx --env-file=.env scripts/yt-endscreens.ts --retry-failed
//   add --dry-run to build the end screen but NOT save (changes are discarded)
//
// Safety:
//   - Only the End screen editor's own Save is pressed. A request guard (page.route)
//     lets the save through only if it is a pure `video_editor/edit_video` call whose
//     body is {endscreenEdit, externalVideoId, context} for this video with exactly the
//     expected two elements; anything else is aborted and the run stops. The Details
//     page metadata endpoint is blocked outright.
//   - Refuses to start if another Chrome is using .yt-profile.
//   - Stops (exit 3) on a Google login/challenge page — re-auth with
//     `npx tsx scripts/yt-community-auth.ts`.
//   - Resumable: state + log in .parity/yt-endscreens/.

import { PrismaClient } from "@prisma/client";
import { execSync } from "node:child_process";
import { appendFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import type { Page, Response, Route } from "playwright";
import { buildPlan, CHANNEL_ID, type Plan, type PlanItem } from "../lib/endscreen-plan";
import { launchStudio, PROFILE_DIR } from "../lib/yt-studio";

const OUT_DIR = process.env.ENDSCREEN_DIR ?? join(process.cwd(), "..", ".parity", "yt-endscreens");
const STATE = join(OUT_DIR, "state.json");
const PLAN = join(OUT_DIR, "plan.json");
const LOG = join(OUT_DIR, "log.txt");
const SHOTS = join(OUT_DIR, "shots");
const TEMPLATE = "1 video, 1 subscribe";

type EsElement = {
  left: number; top: number; width: number; offsetMs: number; durationMs: number;
  videoEndscreenElement?: { encryptedVideoId?: string; videoType?: string };
  channelEndscreenElement?: { channelId?: string; isSubscribe?: boolean };
  playlistEndscreenElement?: unknown; websiteEndscreenElement?: unknown;
};
type State = {
  done: Record<string, { at: string; target: string; before: EsElement[] | null; after: EsElement[] | null; note?: string }>;
  failed: Record<string, { at: string; error: string; attempts: number }>;
};

class LoginRequired extends Error {}
class GuardTripped extends Error {}

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
const human = (min = 1500, max = 3500) => sleep(min + Math.random() * (max - min));
function log(msg: string) {
  const line = `${new Date().toISOString()} ${msg}`;
  console.log(line);
  appendFileSync(LOG, line + "\n");
}
function loadState(): State {
  return existsSync(STATE) ? JSON.parse(readFileSync(STATE, "utf8")) : { done: {}, failed: {} };
}
function saveState(s: State) { writeFileSync(STATE, JSON.stringify(s, null, 2)); }

function describe(els: EsElement[] | null | undefined): string {
  if (!els || !els.length) return "none";
  return els.map((e) => {
    if (e.videoEndscreenElement) return `video(${e.videoEndscreenElement.videoType === "VIDEO_TYPE_FIXED" ? e.videoEndscreenElement.encryptedVideoId : e.videoEndscreenElement.videoType})`;
    if (e.channelEndscreenElement) return e.channelEndscreenElement.isSubscribe ? "subscribe" : "channel";
    if (e.playlistEndscreenElement) return "playlist";
    if (e.websiteEndscreenElement) return "link";
    return "other";
  }).join("+");
}

// Is this already exactly our standard end screen (so a re-run can skip it)?
function isStandard(els: EsElement[] | null | undefined, target: string): boolean {
  if (!els || els.length !== 2) return false;
  const v = els.find((e) => e.videoEndscreenElement);
  const s = els.find((e) => e.channelEndscreenElement?.isSubscribe);
  if (!v || !s) return false;
  return v.videoEndscreenElement!.videoType === "VIDEO_TYPE_FIXED" && v.videoEndscreenElement!.encryptedVideoId === target &&
    els.every((e) => e.offsetMs === 0 && e.durationMs === 20000) &&
    Math.abs(v.left - 0.0228) < 0.01 && Math.abs(v.top - 0.5245) < 0.03 && Math.abs(s.left - 0.8228) < 0.01 && Math.abs(s.top - 0.549) < 0.03;
}

function profileInUse(): boolean {
  try {
    const out = execSync(`ps ax -o command`, { encoding: "utf8" });
    return out.split("\n").some((l) => l.includes(PROFILE_DIR) && /chrome/i.test(l));
  } catch { return false; }
}

async function checkLogin(page: Page) {
  const url = page.url();
  if (/accounts\.google\.com|\/signin|challenge|ServiceLogin/i.test(url)) throw new LoginRequired(`Google login/challenge at ${url}`);
  const txt = await page.locator("body").innerText({ timeout: 3000 }).catch(() => "");
  if (/Verify it.s you|Confirm it.s you|unusual activity/i.test(txt)) throw new LoginRequired("Google verification prompt");
}

// Open the video editor and capture the video's current end screen from Studio's own
// get_creator_endscreens call.
async function openEditor(page: Page, id: string): Promise<EsElement[] | null> {
  let before: EsElement[] | null | undefined;
  const onResp = async (r: Response) => {
    if (!/creator\/get_creator_endscreens/.test(r.url())) return;
    const body = r.request().postData() ?? "";
    if (!body.includes(`"encryptedVideoIds":["${id}"]`)) return;
    try { const j = await r.json(); before = (j.endscreens?.[0]?.elements ?? []) as EsElement[]; } catch {}
  };
  page.on("response", onResp);
  try {
    for (let attempt = 0; attempt < 3; attempt++) {
      await page.goto(`https://studio.youtube.com/video/${id}/editor`, { waitUntil: "domcontentloaded" }).catch(() => {});
      await sleep(3000);
      await checkLogin(page);
      const ok = await page.locator("#entrypoint-endscreen-row").waitFor({ state: "visible", timeout: 25000 }).then(() => true).catch(() => false);
      if (ok) {
        for (let i = 0; i < 20 && before === undefined; i++) await sleep(500);
        return before ?? null;
      }
      await checkLogin(page);
      log(`  editor not ready (attempt ${attempt + 1}), reloading`);
      await human(4000, 8000);
    }
    throw new Error("video editor did not load");
  } finally {
    page.off("response", onResp);
  }
}

async function openEndscreenEditor(page: Page) {
  const row = page.locator("#entrypoint-endscreen-row");
  const add = row.locator("#add-endscreen-icon-button");
  if (await add.isVisible().catch(() => false)) {
    await add.click();
    await human(1000, 2000);
    await page.locator("tp-yt-paper-item").filter({ hasText: /^\s*Apply template\s*$/ }).first().click({ timeout: 10000 });
  } else {
    await row.locator("ytcp-button").first().click({ timeout: 10000 });
  }
  await page.locator("ytve-endscreen-editor-options-panel").waitFor({ state: "visible", timeout: 20000 });
  await human();
}

async function clearElements(page: Page) {
  const items = page.locator("ytve-endscreen-editor-preview-overlay-item.visible");
  for (let k = 0; k < 12 && (await items.count()) > 0; k++) {
    await items.first().click();
    await human(600, 1200);
    await page.locator("ytve-endscreen-editor-options-panel #delete").click({ timeout: 10000 });
    await human(800, 1500);
  }
  if ((await items.count()) > 0) throw new Error("could not clear existing end screen elements");
}

async function applyTemplate(page: Page) {
  const card = page.locator(`ytve-endscreen-template-picker [role=gridcell][aria-label='${TEMPLATE}']`).first();
  await card.waitFor({ state: "visible", timeout: 15000 });
  await card.click();
  await human();
  const n = await page.locator("ytve-endscreen-editor-preview-overlay-item.visible").count();
  if (n !== 2) throw new Error(`template produced ${n} elements, expected 2`);
}

async function setVideo(page: Page, target: string) {
  // The video element is the resizeable one (subscribe is a fixed-size circle).
  await page.locator("ytve-endscreen-editor-preview-overlay-item.visible.resizeable").first().click();
  await human(800, 1500);
  const panel = page.locator("ytve-endscreen-editor-options-panel");
  await panel.getByText("Video element", { exact: true }).waitFor({ timeout: 10000 });
  const choose = panel.getByText("Choose specific video", { exact: true });
  if (await choose.isVisible().catch(() => false)) await choose.click();
  else await panel.locator("ytcp-icon-button, [aria-label*='dit']").last().click(); // pencil on an already-fixed video
  const dlg = page.locator("ytcp-video-pick-dialog-contents");
  await dlg.waitFor({ state: "visible", timeout: 15000 });
  await human(800, 1500);
  const search = page.getByPlaceholder("Search your videos");
  for (let attempt = 0; attempt < 3; attempt++) {
    await search.fill("");
    await search.pressSequentially(target, { delay: 60 + Math.random() * 60 });
    await page.keyboard.press("Enter");
    const card = dlg.locator("ytcp-entity-card", { has: page.locator(`.thumbnail[style*='/${target}/']`) });
    const ok = await card.first().waitFor({ state: "visible", timeout: 12000 }).then(() => true).catch(() => false);
    if (ok) { await human(600, 1200); await card.first().click(); break; }
    log(`  search for ${target} returned no card (attempt ${attempt + 1})`);
    await human(2000, 4000);
    if (attempt === 2) throw new Error(`target video ${target} not found in picker`);
  }
  await human();
  const txt = await panel.innerText();
  if (!/Video: /.test(txt)) throw new Error("video element did not take the chosen video");
}

async function guardedSave(page: Page, id: string, target: string): Promise<EsElement[] | null> {
  let violation = "";
  let sent: any = null;
  const guard = async (route: Route) => {
    const req = route.request();
    if (/video_manager\/metadata_update/.test(req.url())) { violation = "metadata_update attempted"; return route.abort(); }
    let body: any;
    try { body = JSON.parse(req.postData() ?? ""); } catch { violation = "unparseable edit_video body"; return route.abort(); }
    const keys = Object.keys(body).sort().join(",");
    const els: EsElement[] = body.endscreenEdit?.endscreen?.elements ?? [];
    const v = els.filter((e) => e.videoEndscreenElement);
    const s = els.filter((e) => e.channelEndscreenElement);
    const problems: string[] = [];
    if (keys !== "context,endscreenEdit,externalVideoId") problems.push(`keys=${keys}`);
    if (Object.keys(body.endscreenEdit ?? {}).join(",") !== "endscreen") problems.push(`endscreenEdit keys=${Object.keys(body.endscreenEdit ?? {})}`);
    if (body.externalVideoId !== id || body.endscreenEdit?.endscreen?.encryptedVideoId !== id) problems.push("wrong video id");
    if (els.length !== 2 || v.length !== 1 || s.length !== 1) problems.push(`elements=${describe(els)}`);
    if (v[0] && (v[0].videoEndscreenElement!.videoType !== "VIDEO_TYPE_FIXED" || v[0].videoEndscreenElement!.encryptedVideoId !== target)) problems.push(`video element=${JSON.stringify(v[0].videoEndscreenElement)}`);
    if (s[0] && (!s[0].channelEndscreenElement!.isSubscribe || s[0].channelEndscreenElement!.channelId !== CHANNEL_ID)) problems.push("subscribe element wrong");
    if (problems.length) { violation = problems.join("; "); return route.abort(); }
    sent = body;
    return route.continue();
  };
  await page.route("**/youtubei/v1/video_editor/edit_video**", guard);
  await page.route("**/youtubei/v1/video_manager/metadata_update**", guard);

  let after: EsElement[] | null | undefined;
  let saveStatus = 0;
  let saveBody = "";
  const onResp = async (r: Response) => {
    if (/video_editor\/edit_video/.test(r.url())) { saveStatus = r.status(); saveBody = await r.text().catch(() => ""); }
    if (/creator\/get_creator_endscreens/.test(r.url()) && (r.request().postData() ?? "").includes(`"encryptedVideoIds":["${id}"]`)) {
      try { const j = await r.json(); after = (j.endscreens?.[0]?.elements ?? []) as EsElement[]; } catch {}
    }
  };
  page.on("response", onResp);
  try {
    const save = page.locator("ytcp-button.ytveControlBarSaveButton");
    await save.waitFor({ state: "visible", timeout: 10000 });
    if ((await save.getAttribute("aria-disabled")) === "true" || (await save.locator("button").getAttribute("disabled")) !== null) {
      throw new Error("End screen Save is disabled");
    }
    await save.click();
    for (let i = 0; i < 60 && !saveStatus && !violation; i++) await sleep(500);
    if (violation) throw new GuardTripped(`save blocked by guard: ${violation}`);
    if (saveStatus !== 200) throw new Error(`edit_video returned ${saveStatus}: ${saveBody.slice(0, 300)}`);
    if (/"error"/.test(saveBody)) throw new Error(`edit_video error: ${saveBody.slice(0, 300)}`);
    for (let i = 0; i < 30 && after === undefined; i++) await sleep(500);
    return after ?? (sent?.endscreenEdit?.endscreen?.elements ?? null);
  } finally {
    page.off("response", onResp);
    await page.unroute("**/youtubei/v1/video_editor/edit_video**").catch(() => {});
    await page.unroute("**/youtubei/v1/video_manager/metadata_update**").catch(() => {});
  }
}

async function processOne(page: Page, item: PlanItem, state: State, dryRun: boolean) {
  const id = item.youtubeVideoId;
  const target = item.target.youtubeVideoId;
  log(`→ ${id} "${item.title}" ⇒ ${target} "${item.target.title}"${item.isLast ? " [last → next course]" : ""}`);
  const before = await openEditor(page, id);
  log(`  before: ${describe(before)}`);
  if (isStandard(before, target)) {
    state.done[id] = { at: new Date().toISOString(), target, before, after: before, note: "already standard" };
    delete state.failed[id];
    saveState(state);
    log(`  already standard — skipped`);
    return;
  }
  await human();
  await openEndscreenEditor(page);
  await clearElements(page);
  await applyTemplate(page);
  await setVideo(page, target);
  if (dryRun) {
    mkdirSync(SHOTS, { recursive: true });
    await page.screenshot({ path: join(SHOTS, `dry-${id}.png`) });
    log(`  [dry-run] built, not saving`);
    return;
  }
  const after = await guardedSave(page, id, target);
  if (!after || !isStandard(after, target)) throw new Error(`post-save read-back not standard: ${describe(after)} ${JSON.stringify(after)?.slice(0, 300)}`);
  state.done[id] = { at: new Date().toISOString(), target, before, after };
  delete state.failed[id];
  saveState(state);
  log(`  ✓ saved: ${describe(after)}`);
}

async function main() {
  const args = process.argv.slice(2);
  const has = (f: string) => args.includes(f);
  const get = (f: string) => { const i = args.indexOf(f); return i >= 0 ? args[i + 1] : undefined; };
  mkdirSync(OUT_DIR, { recursive: true });

  let plan: Plan;
  if (has("--plan") || !existsSync(PLAN)) {
    const prisma = new PrismaClient();
    plan = await buildPlan(prisma);
    await prisma.$disconnect();
    writeFileSync(PLAN, JSON.stringify(plan, null, 2));
    log(`plan: ${plan.items.length} videos, ${plan.skipped.length} skipped`);
    if (has("--plan")) return;
  } else plan = JSON.parse(readFileSync(PLAN, "utf8"));

  const state = loadState();
  let queue: PlanItem[];
  if (get("--video")) queue = plan.items.filter((i) => i.youtubeVideoId === get("--video"));
  else if (has("--retry-failed")) queue = plan.items.filter((i) => state.failed[i.youtubeVideoId]);
  else if (has("--all")) queue = plan.items.filter((i) => !state.done[i.youtubeVideoId]);
  else { console.error("Need --plan, --video <id>, --all or --retry-failed"); process.exit(1); }
  if (get("--limit")) queue = queue.slice(0, Number(get("--limit")));
  if (!queue.length) { log("nothing to do"); return; }
  const dryRun = has("--dry-run");
  const maxAttempts = Number(get("--attempts") ?? 2);

  if (profileInUse()) { log("ABORT: another Chrome is using .yt-profile (community quiz-post tool running?)"); process.exit(2); }

  log(`run: ${queue.length} videos${dryRun ? " (dry-run)" : ""}`);
  const ctx = await launchStudio();
  ctx.on("page", (p) => p.on("dialog", (d) => d.accept().catch(() => {})));
  let page = ctx.pages()[0] ?? (await ctx.newPage());
  page.on("dialog", (d) => d.accept().catch(() => {})); // "leave page?" → discard unsaved edits
  let consecutiveFails = 0;
  try {
    for (const [n, item] of queue.entries()) {
      for (let attempt = 1; attempt <= maxAttempts; attempt++) {
        try {
          await processOne(page, item, state, dryRun);
          consecutiveFails = 0;
          break;
        } catch (e: any) {
          if (e instanceof LoginRequired || e instanceof GuardTripped) throw e;
          const msg = String(e?.message ?? e).split("\n")[0];
          log(`  ✗ attempt ${attempt}: ${msg}`);
          mkdirSync(SHOTS, { recursive: true });
          await page.screenshot({ path: join(SHOTS, `fail-${item.youtubeVideoId}-${attempt}.png`) }).catch(() => {});
          if (attempt === maxAttempts) {
            const prev = state.failed[item.youtubeVideoId]?.attempts ?? 0;
            state.failed[item.youtubeVideoId] = { at: new Date().toISOString(), error: msg, attempts: prev + attempt };
            saveState(state);
            consecutiveFails++;
          }
          if (page.isClosed()) page = await ctx.newPage();
          await human(5000, 10000);
        }
      }
      if (consecutiveFails >= 5) { log("ABORT: 5 videos failed in a row — Studio may have changed; stopping"); break; }
      if (n < queue.length - 1) await human(4000, 9000);
    }
  } catch (e: any) {
    if (e instanceof LoginRequired) {
      log(`STOP: ${e.message}. Donald needs to log in again: cd edu-web && npx tsx scripts/yt-community-auth.ts`);
      process.exitCode = 3;
    } else if (e instanceof GuardTripped) {
      log(`STOP: ${e.message}`);
      process.exitCode = 4;
    } else throw e;
  } finally {
    await ctx.close().catch(() => {});
    const s = loadState();
    log(`state: ${Object.keys(s.done).length} done, ${Object.keys(s.failed).length} failed`);
  }
}

main().catch((e) => { log(`FATAL ${e?.stack ?? e}`); process.exit(1); });
