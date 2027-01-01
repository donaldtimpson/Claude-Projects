import { describe, expect, it } from "vitest";
import { experimentBodyProblems, isAllowedRequest, uploadIdOf } from "@/lib/thumbs/studio-guard";

const YTI = "https://studio.youtube.com/youtubei/v1";
const KEY = "?alt=json&key=xyz";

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

  it("readonly still allows ordinary read POSTs the page needs", () => {
    expect(isAllowedRequest(`${YTI}/creator/get_creator_videos${KEY}`, "POST", "readonly")).toBe(true);
    expect(isAllowedRequest(`${YTI}/att/get${KEY}`, "POST", "readonly")).toBe(true);
  });
});

describe("create-ab pinned requests", () => {
  const MDU = `${YTI}/video_manager/metadata_update${KEY}`;
  const UPLOAD = "https://upload.youtube.com/upload/studiothumbnail?authuser=0&upload_id=abc&upload_protocol=resumable";
  const arms = [
    { imageName: "CUSTOM_THUMBNAIL_IMAGE_NAME_DEFAULT" },
    { scottyImage: { encryptedResourceId: "r2", format: "jpeg" } },
    { scottyImage: { encryptedResourceId: "r3", format: "jpeg" } },
  ];
  const create = (extra: Record<string, unknown> = {}, init: Record<string, unknown> = {}) =>
    JSON.stringify({
      context: { client: {} },
      encryptedVideoId: "L1Cdz0pCc84",
      videoReadMask: { all: true },
      flowType: "X",
      videoCreatorExperiment: { initializeExperiment: { experimentArms: arms, enableThumbnailP13n: false, ...init } },
      ...extra,
    });

  it("create-ab allows the pinned thumbnail upload; readonly blocks it", () => {
    expect(isAllowedRequest(UPLOAD, "POST", "create-ab")).toBe(true);
    expect(isAllowedRequest(UPLOAD, "PUT", "create-ab")).toBe(true);
    expect(isAllowedRequest(UPLOAD, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest("https://upload.youtube.com/upload/studio?x=1", "POST", "create-ab")).toBe(false);
  });

  it("create-ab allows the resumable data leg of a thumbnail upload only", () => {
    const data = "https://upload.youtube.com/?authuser=0&upload_id=AB12&upload_protocol=resumable&origin=x";
    expect(isAllowedRequest(data, "POST", "create-ab")).toBe(true);
    expect(isAllowedRequest(data, "POST", "readonly")).toBe(false);
    expect(isAllowedRequest("https://upload.youtube.com/?authuser=0&upload_protocol=resumable", "POST", "create-ab")).toBe(false);
    expect(isAllowedRequest("https://upload.youtube.com/upload/studio?upload_id=AB12&upload_protocol=resumable", "POST", "create-ab")).toBe(false);
    expect(uploadIdOf(data)).toBe("AB12");
  });

  it("create-ab allows a pure thumbnail-only initializeExperiment metadata_update", () => {
    expect(isAllowedRequest(MDU, "POST", "create-ab", create())).toBe(true);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({}, { enableThumbnailP13n: undefined }))).toBe(true);
  });

  it("readonly blocks the experiment metadata_update", () => {
    expect(isAllowedRequest(MDU, "POST", "readonly", create())).toBe(false);
  });

  it("create-ab still blocks metadata_update without a body or carrying anything else", () => {
    expect(isAllowedRequest(MDU, "POST", "create-ab")).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", "not json")).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", JSON.stringify({ encryptedVideoId: "x", title: { newTitle: "t" } }))).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({ title: { newTitle: "t" } }))).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({ description: { newDescription: "d" } }))).toBe(false);
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({ privacyState: { newPrivacy: "PRIVATE" } }))).toBe(false);
  });

  it("create-ab blocks Dynamic Thumbnails, title arms and other experiment commands", () => {
    expect(isAllowedRequest(MDU, "POST", "create-ab", create({}, { enableThumbnailP13n: true }))).toBe(false);
    const titled = JSON.stringify({ encryptedVideoId: "x", videoCreatorExperiment: { initializeExperiment: { experimentArms: [{ title: { textSegments: [{ text: "t" }] } }, arms[1]] } } });
    expect(isAllowedRequest(MDU, "POST", "create-ab", titled)).toBe(false);
    const del = JSON.stringify({ encryptedVideoId: "x", videoCreatorExperiment: { deleteExperiment: {} } });
    expect(isAllowedRequest(MDU, "POST", "create-ab", del)).toBe(false);
    const one = JSON.stringify({ encryptedVideoId: "x", videoCreatorExperiment: { initializeExperiment: { experimentArms: [arms[0]] } } });
    expect(isAllowedRequest(MDU, "POST", "create-ab", one)).toBe(false);
  });

  it("experimentBodyProblems checks the video id when given", () => {
    expect(experimentBodyProblems(create(), "L1Cdz0pCc84")).toEqual([]);
    expect(experimentBodyProblems(create(), "XQolZDm7tTQ").join(" ")).toMatch(/video/);
  });
});
