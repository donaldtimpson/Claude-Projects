import { describe, expect, it } from "vitest";
import { experimentBodyProblems, isAllowedRequest, isQuietBlock, READ_POSTS, SESSION_POSTS, uploadIdOf } from "@/lib/thumbs/studio-guard";

const YTI = "https://studio.youtube.com/youtubei/v1";
const KEY = "?alt=json&key=xyz";
const VIDEO = "L1Cdz0pCc84";

describe("isAllowedRequest", () => {
  it("guard blocks metadata_update in both modes", () => {
    const u = `${YTI}/video_manager/metadata_update${KEY}`;
    expect(isAllowedRequest(u, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest(u, "POST", "create-ab")).toBe(false);
  });

  it("blocks the other known mutating endpoints in both modes", () => {
    for (const path of ["video_editor/edit_video", "creator/update_creator_thing", "upload/something"]) {
      expect(isAllowedRequest(`${YTI}/${path}${KEY}`, "POST", "readonly")).toBe(false);
      expect(isAllowedRequest(`${YTI}/${path}${KEY}`, "POST", "create-ab")).toBe(false);
    }
  });

  it("readonly blocks a POST containing experiment", () => {
    expect(isAllowedRequest(`${YTI}/creator/create_experiment${KEY}`, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest(`${YTI}/some/Experiment_thing${KEY}`, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest(`${YTI}/some/set_thumbnail${KEY}`, "POST", "readonly")).toBe(false);
  });

  it("GET of anything allowed", () => {
    for (const u of [`${YTI}/video_manager/metadata_update`, `${YTI}/creator/create_experiment`, "https://i.ytimg.com/vi/x/hqdefault.jpg"]) {
      expect(isAllowedRequest(u, "GET", "readonly")).toBe(true);
      expect(isAllowedRequest(u, "get", "create-ab")).toBe(true);
    }
  });

  it("allows the observed read POSTs the page needs, in both modes", () => {
    for (const mode of ["readonly", "create-ab"] as const) {
      expect(isAllowedRequest(`${YTI}/creator/get_creator_videos${KEY}`, "POST", mode)).toBe(true);
      expect(isAllowedRequest(`${YTI}/att/get${KEY}`, "POST", mode)).toBe(true);
      expect(isAllowedRequest(`${YTI}/log_event${KEY}`, "POST", mode)).toBe(true);
    }
  });
});

describe("non-GET allow-list", () => {
  it("every pinned read POST is a literal studio youtubei path with a read-style name", () => {
    expect(READ_POSTS.length).toBeGreaterThan(5);
    for (const p of READ_POSTS) {
      expect(p.startsWith("studio.youtube.com/youtubei/v1/")).toBe(true);
      expect(p).not.toMatch(/update|edit|set_|create|delete|upload|experiment|thumbnail|feedback/i);
    }
  });

  it("blocks an unlisted youtubei POST that no deny pattern names, in both modes", () => {
    for (const path of ["creator/enqueue_creator_bulk_action", "video_manager/something_new", "playlist/add", "comment/create_comment", "feedback"]) {
      expect(isAllowedRequest(`${YTI}/${path}${KEY}`, "POST", "readonly")).toBe(false);
      expect(isAllowedRequest(`${YTI}/${path}${KEY}`, "POST", "create-ab")).toBe(false);
    }
  });

  it("allows the observed Google session/telemetry POSTs as exact literals only", () => {
    expect(SESSION_POSTS).toEqual([
      "accounts.youtube.com/RotateCookies",
      "jnn-pa.googleapis.com/$rpc/google.internal.waa.v1.Waa/GenerateIT",
      "play.google.com/log",
    ]);
    for (const mode of ["readonly", "create-ab"] as const) {
      expect(isAllowedRequest("https://play.google.com/log?format=json&hasfast=true", "POST", mode)).toBe(true);
      expect(isAllowedRequest("https://jnn-pa.googleapis.com/$rpc/google.internal.waa.v1.Waa/GenerateIT", "POST", mode)).toBe(true);
      expect(isAllowedRequest("https://accounts.youtube.com/RotateCookies", "POST", mode)).toBe(true);
      expect(isAllowedRequest("https://play.google.com/log/other", "POST", mode)).toBe(false);
      expect(isAllowedRequest("https://accounts.google.com/RotateCookies", "POST", mode)).toBe(false);
    }
  });

  it("feedback is blocked but marked quiet (page-load dismissal pings, not a commit)", () => {
    expect(isAllowedRequest(`${YTI}/feedback${KEY}`, "POST", "create-ab")).toBe(false);
    expect(isQuietBlock(`${YTI}/feedback${KEY}`)).toBe(true);
    expect(isQuietBlock(`${YTI}/video_manager/metadata_update${KEY}`)).toBe(false);
    expect(isQuietBlock(`https://www.youtube.com/youtubei/v1/feedback`)).toBe(false);
  });

  it("blocks PUT/PATCH/DELETE even on a read path, and non-GETs to other hosts", () => {
    for (const m of ["PUT", "PATCH", "DELETE"]) expect(isAllowedRequest(`${YTI}/creator/get_creator_videos${KEY}`, m, "create-ab")).toBe(false);
    expect(isAllowedRequest("https://www.youtube.com/youtubei/v1/creator/get_creator_videos", "POST", "create-ab")).toBe(false);
    expect(isAllowedRequest("https://example.com/youtubei/v1/att/get", "POST", "readonly")).toBe(false);
    expect(isAllowedRequest("https://www.googleapis.com/youtube/v3/videos?part=snippet", "PUT", "create-ab")).toBe(false);
  });
});

describe("create-ab pinned requests", () => {
  const MDU = `${YTI}/video_manager/metadata_update${KEY}`;
  const UPLOAD = "https://upload.youtube.com/upload/studiothumbnail?authuser=0";
  const DATA = "https://upload.youtube.com/?authuser=0&upload_id=AB12&upload_protocol=resumable&origin=x";
  const issued = new Set(["AB12"]);
  const arms = [
    { imageName: "CUSTOM_THUMBNAIL_IMAGE_NAME_DEFAULT" },
    { scottyImage: { encryptedResourceId: "r2", format: "jpeg" } },
    { scottyImage: { encryptedResourceId: "r3", format: "jpeg" } },
  ];
  const create = (extra: Record<string, unknown> = {}, init: Record<string, unknown> = {}, vce: Record<string, unknown> = {}) =>
    JSON.stringify({
      context: { client: {} },
      encryptedVideoId: VIDEO,
      videoReadMask: { all: true },
      flowType: "X",
      videoCreatorExperiment: { initializeExperiment: { experimentArms: arms, enableThumbnailP13n: false, ...init }, ...vce },
      ...extra,
    });
  const live = (body?: string) => isAllowedRequest(MDU, "POST", "create-ab", body, { videoId: VIDEO });

  it("create-ab allows the pinned thumbnail upload init; readonly blocks it", () => {
    expect(isAllowedRequest(UPLOAD, "POST", "create-ab")).toBe(true);
    expect(isAllowedRequest(UPLOAD, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest(UPLOAD, "POST", "readonly", null, { allowThumbnailUpload: true })).toBe(true);
    expect(isAllowedRequest("https://upload.youtube.com/upload/studio?x=1", "POST", "create-ab")).toBe(false);
  });

  it("allows a resumable data leg only for an upload_id issued by a studiothumbnail init", () => {
    expect(isAllowedRequest(DATA, "POST", "create-ab", null, { issuedUploadIds: issued })).toBe(true);
    expect(isAllowedRequest(DATA, "PUT", "create-ab", null, { issuedUploadIds: issued })).toBe(true);
    expect(isAllowedRequest(DATA, "POST", "create-ab")).toBe(false);
    expect(isAllowedRequest(DATA, "POST", "create-ab", null, { issuedUploadIds: new Set(["OTHER"]) })).toBe(false);
    expect(isAllowedRequest(DATA, "POST", "readonly", null, { issuedUploadIds: issued })).toBe(false);
    expect(isAllowedRequest(DATA, "POST", "readonly", null, { issuedUploadIds: issued, allowThumbnailUpload: true })).toBe(true);
    expect(isAllowedRequest("https://upload.youtube.com/?upload_id=AB12", "POST", "create-ab", null, { issuedUploadIds: issued })).toBe(false);
    expect(isAllowedRequest("https://upload.youtube.com/upload/studio?upload_id=AB12&upload_protocol=resumable", "POST", "create-ab", null, { issuedUploadIds: issued })).toBe(false);
    expect(uploadIdOf(DATA)).toBe("AB12");
  });

  it("create-ab allows a pure thumbnail-only initializeExperiment metadata_update for this video", () => {
    expect(live(create())).toBe(true);
    expect(live(create({}, { enableThumbnailP13n: undefined }))).toBe(true);
  });

  it("allows exactly one experiment creation per run", () => {
    expect(isAllowedRequest(MDU, "POST", "create-ab", create(), { videoId: VIDEO, creationsStarted: 0 })).toBe(true);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create(), { videoId: VIDEO, creationsStarted: 1 })).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create(), { videoId: VIDEO, creationsStarted: 2 })).toBe(false);
  });

  it("binds the creation to the run's video", () => {
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({ encryptedVideoId: "XQolZDm7tTQ" }), { videoId: VIDEO })).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create(), {})).toBe(false);
    expect(experimentBodyProblems(create(), VIDEO)).toEqual([]);
    expect(experimentBodyProblems(create(), "XQolZDm7tTQ").join(" ")).toMatch(/video/);
  });

  it("readonly blocks the experiment metadata_update, even with upload allowance", () => {
    expect(isAllowedRequest(MDU, "POST", "readonly", create(), { videoId: VIDEO, allowThumbnailUpload: true })).toBe(false);
  });

  it("create-ab still blocks metadata_update without a body or carrying anything else", () => {
    expect(live()).toBe(false);
    expect(live("not json")).toBe(false);
    expect(live(JSON.stringify({ encryptedVideoId: VIDEO, title: { newTitle: "t" } }))).toBe(false);
    for (const extra of [{ title: { newTitle: "t" } }, { description: { newDescription: "d" } }, { privacyState: { newPrivacy: "PRIVATE" } }, { tags: { newTags: ["x"] } }, { category: { newCategoryId: 27 } }, { categoryId: 27 }]) {
      expect(live(create(extra))).toBe(false);
    }
  });

  it("blocks metadata_update on any host but studio.youtube.com", () => {
    expect(isAllowedRequest(`https://www.youtube.com/youtubei/v1/video_manager/metadata_update${KEY}`, "POST", "create-ab", create(), { videoId: VIDEO })).toBe(false);
  });

  it("create-ab blocks Dynamic Thumbnails, title arms and other experiment commands", () => {
    expect(live(create({}, { enableThumbnailP13n: true }))).toBe(false);
    expect(live(create({}, { somethingNew: 1 }))).toBe(false);
    expect(live(create({}, {}, { deleteExperiment: {} }))).toBe(false);
    const mk = (vce: unknown) => JSON.stringify({ encryptedVideoId: VIDEO, videoCreatorExperiment: vce });
    expect(live(mk({ initializeExperiment: { experimentArms: [{ title: { textSegments: [{ text: "t" }] } }, arms[1]] } }))).toBe(false);
    expect(live(mk({ initializeExperiment: { experimentArms: [{ imageName: "X", title: { textSegments: [] } }, arms[1]] } }))).toBe(false);
    expect(live(mk({ deleteExperiment: {} }))).toBe(false);
    expect(live(mk({ initializeExperiment: { experimentArms: [arms[0]] } }))).toBe(false);
    expect(live(mk({ initializeExperiment: { experimentArms: [...arms, arms[1]] } }))).toBe(false);
  });
});
