import test from "node:test";
import assert from "node:assert/strict";
import {
  checkSingleChannel,
  dedupeValidVideoIds,
  extractYouTubeErrorInfo,
  liveFromVideoItem,
  refreshLiveStatuses,
} from "../functions/live-status/discovery.ts";

const CH_1 = "UCSzOZ97LOpU-_AVlGfmD4rQ"; // Bhakthi TV
const CH_2 = "UCS2Y83GD-fc7qqgNW5uj41g"; // SVBC TTD
const CH_3 = "UCPXTXMecYqnRKNdqdVOGSFg"; // TV9 Telugu
const NOW = "2026-12-23T12:00:00.000Z";

function jsonRes(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json" },
  });
}

test("active public broadcast with actualStartTime and no actualEndTime is LIVE", () => {
  const status = liveFromVideoItem(
    CH_1,
    {
      id: "abcDEF12345",
      snippet: {
        title: "Bhakthi Live",
        liveBroadcastContent: "live",
        thumbnails: { high: { url: "https://i.ytimg.com/vi/abcDEF12345/hqdefault.jpg" } },
      },
      status: { privacyStatus: "public", embeddable: true },
      liveStreamingDetails: { actualStartTime: "2026-12-23T06:00:00Z" },
    },
    NOW,
  );
  assert.equal(status.isLive, true);
  assert.equal(status.status, "live");
  assert.equal(status.videoId, "abcDEF12345");
  assert.equal(status.embeddable, true);
  assert.equal(status.errorReason, null);
});

test("non-embeddable active broadcast flags embeddable=false and not_embeddable reason", () => {
  const status = liveFromVideoItem(
    CH_1,
    {
      id: "abcDEF12345",
      snippet: { title: "Restricted Live", liveBroadcastContent: "live" },
      status: { privacyStatus: "public", embeddable: false },
      liveStreamingDetails: { actualStartTime: "2026-12-23T06:00:00Z" },
    },
    NOW,
  );
  assert.equal(status.isLive, true);
  assert.equal(status.embeddable, false);
  assert.equal(status.errorReason, "not_embeddable");
});

test("ended, scheduled, private, unlisted, and missing-start broadcasts are NEVER live", () => {
  const cases = [
    {
      name: "ended",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "live" },
        status: { privacyStatus: "public", embeddable: true },
        liveStreamingDetails: {
          actualStartTime: "2026-12-23T05:00:00Z",
          actualEndTime: "2026-12-23T08:00:00Z",
        },
      },
    },
    {
      name: "scheduled upcoming",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "upcoming" },
        status: { privacyStatus: "public", embeddable: true },
        liveStreamingDetails: { scheduledStartTime: "2026-12-24T05:00:00Z" },
      },
    },
    {
      name: "live flag without actualStartTime",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "live" },
        status: { privacyStatus: "public", embeddable: true },
        liveStreamingDetails: {},
      },
    },
    {
      name: "private",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "live" },
        status: { privacyStatus: "private", embeddable: true },
        liveStreamingDetails: { actualStartTime: "2026-12-23T06:00:00Z" },
      },
    },
    {
      name: "unlisted",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "live" },
        status: { privacyStatus: "unlisted", embeddable: true },
        liveStreamingDetails: { actualStartTime: "2026-12-23T06:00:00Z" },
      },
    },
    {
      name: "missing privacyStatus",
      video: {
        id: "abcDEF12345",
        snippet: { liveBroadcastContent: "live" },
        status: { embeddable: true },
        liveStreamingDetails: { actualStartTime: "2026-12-23T06:00:00Z" },
      },
    },
  ];
  for (const tc of cases) {
    const res = liveFromVideoItem(CH_1, tc.video, NOW);
    assert.equal(res.isLive, false, `${tc.name} must not be live`);
    assert.equal(res.status, "offline", `${tc.name} must map to offline`);
    assert.equal(res.videoId, null, `${tc.name} must clear videoId`);
  }
});

test("dedupeValidVideoIds filters invalid IDs and removes duplicates", () => {
  assert.deepEqual(
    dedupeValidVideoIds(["abcDEF12345", "bad", "abcDEF12345", null, "xyz12345678"]),
    ["abcDEF12345", "xyz12345678"],
  );
});

test("extractYouTubeErrorInfo sanitizes errors and never exposes keys or raw messages", () => {
  const secretKey = "FAKE_TEST_KEY_SHOULD_NOT_APPEAR";
  const info400 = extractYouTubeErrorInfo(
    400,
    JSON.stringify({
      error: {
        code: 400,
        message: `API key ${secretKey} is invalid`,
        details: [{ reason: "API_KEY_INVALID" }],
      },
    }),
  );
  assert.equal(info400.httpStatus, 400);
  assert.equal(info400.reason, "API_KEY_INVALID");
  assert.equal(info400.isGlobalFatal, true);
  assert.ok(!info400.reason.includes(secretKey));

  const info403 = extractYouTubeErrorInfo(
    403,
    JSON.stringify({ error: { code: 403, errors: [{ reason: "quotaExceeded" }] } }),
  );
  assert.equal(info403.reason, "quotaExceeded");
  assert.equal(info403.isGlobalFatal, true);

  const info429 = extractYouTubeErrorInfo(
    429,
    JSON.stringify({ error: { code: 429, errors: [{ reason: "rateLimitExceeded" }] } }),
  );
  assert.equal(info429.reason, "rateLimitExceeded");
  assert.equal(info429.isGlobalFatal, true);

  const infoBadPlaylist = extractYouTubeErrorInfo(
    400,
    JSON.stringify({ error: { code: 400, errors: [{ reason: "playlistNotFound" }] } }),
  );
  assert.equal(infoBadPlaylist.isGlobalFatal, false);
});

test("HTTP 400 API_KEY_INVALID short-circuits immediately on batched channels.list", async () => {
  let calls = 0;
  const outcome = await refreshLiveStatuses({
    channelIds: [CH_1, CH_2, CH_3],
    previousPayload: null,
    checkedAt: NOW,
    apiKey: "test-key",
    searchFallbackEnabled: false,
    maxSearchFallbackPerRefresh: 0,
    fetchImpl: async () => {
      calls++;
      return jsonRes(
        { error: { code: 400, details: [{ reason: "API_KEY_INVALID" }] } },
        400,
      );
    },
  });
  assert.equal(calls, 1, "Must stop after 1 failed channels.list call instead of hammering 3+ times");
  assert.equal(outcome.anySucceeded, false);
  assert.equal(outcome.globalErrorReason, "API_KEY_INVALID");
  assert.equal(outcome.globalErrorStatus, 400);
  assert.ok(outcome.payload.every((item) => item.status === "unavailable"));
});

test("HTTP 403 quotaExceeded and HTTP 429 short-circuit immediately", async () => {
  for (const [httpStatus, reason] of [
    [403, "quotaExceeded"],
    [429, "rateLimitExceeded"],
  ]) {
    let calls = 0;
    const outcome = await refreshLiveStatuses({
      channelIds: [CH_1, CH_2],
      previousPayload: null,
      checkedAt: NOW,
      apiKey: "test-key",
      searchFallbackEnabled: false,
      maxSearchFallbackPerRefresh: 0,
      fetchImpl: async () => {
        calls++;
        return jsonRes({ error: { code: httpStatus, errors: [{ reason }] } }, httpStatus);
      },
    });
    assert.equal(calls, 1);
    assert.equal(outcome.anySucceeded, false);
    assert.equal(outcome.globalErrorReason, reason);
    assert.equal(outcome.globalErrorStatus, httpStatus);
  }
});

test("missing channel from channels.list returns unavailable without calling playlistItems", async () => {
  const seenUrls = [];
  const outcome = await refreshLiveStatuses({
    channelIds: [CH_1, CH_2],
    previousPayload: null,
    checkedAt: NOW,
    apiKey: "test-key",
    searchFallbackEnabled: false,
    maxSearchFallbackPerRefresh: 0,
    fetchImpl: async (url) => {
      seenUrls.push(url);
      if (url.includes("/channels?")) {
        return jsonRes({
          items: [
            { id: CH_1, contentDetails: { relatedPlaylists: { uploads: "UUSzOZ97LOpU-_AVlGfmD4rQ" } } },
          ],
        });
      }
      if (url.includes("/playlistItems?")) {
        return jsonRes({ items: [] });
      }
      return jsonRes({ items: [] });
    },
  });
  const ch1 = outcome.payload.find((c) => c.channelId === CH_1);
  const ch2 = outcome.payload.find((c) => c.channelId === CH_2);
  assert.equal(ch1.status, "offline");
  assert.equal(ch2.status, "unavailable");
  assert.equal(ch2.errorReason, "channelNotFound");
  assert.equal(ch2.upstreamStatus, 404);
  assert.equal(outcome.anySucceeded, true);
  assert.equal(
    seenUrls.filter((u) => u.includes("/playlistItems?")).length,
    1,
    "Should only call playlistItems for verified existing channel",
  );
});

test("invalid channel ID format returns invalidChannelId without network call", async () => {
  let called = false;
  const { result } = await checkSingleChannel("BAD_ID", "UU_bad", NOW, false, {
    apiKey: "test-key",
    fetchImpl: async () => {
      called = true;
      return jsonRes({});
    },
  });
  assert.equal(called, false);
  assert.equal(result.status, "unavailable");
  assert.equal(result.errorReason, "invalidChannelId");
});

test("per-channel HTTP 400 playlistNotFound does not fail sibling channels", async () => {
  const outcome = await refreshLiveStatuses({
    channelIds: [CH_1, CH_2],
    previousPayload: null,
    checkedAt: NOW,
    apiKey: "test-key",
    searchFallbackEnabled: false,
    maxSearchFallbackPerRefresh: 0,
    fetchImpl: async (url) => {
      if (url.includes("/channels?")) {
        return jsonRes({
          items: [
            { id: CH_1, contentDetails: { relatedPlaylists: { uploads: "UU_ONE" } } },
            { id: CH_2, contentDetails: { relatedPlaylists: { uploads: "UU_TWO" } } },
          ],
        });
      }
      if (url.includes("playlistId=UU_ONE")) {
        return jsonRes({ error: { code: 400, errors: [{ reason: "playlistNotFound" }] } }, 400);
      }
      if (url.includes("playlistId=UU_TWO")) {
        return jsonRes({ items: [{ contentDetails: { videoId: "vidLIVE1234" } }] });
      }
      if (url.includes("/videos?")) {
        return jsonRes({
          items: [
            {
              id: "vidLIVE1234",
              snippet: { title: "SVBC Live", liveBroadcastContent: "live" },
              status: { privacyStatus: "public", embeddable: true },
              liveStreamingDetails: { actualStartTime: "2026-12-23T01:00:00Z" },
            },
          ],
        });
      }
      return jsonRes({ items: [] });
    },
  });
  assert.equal(outcome.anySucceeded, true);
  assert.equal(outcome.payload.find((c) => c.channelId === CH_1).status, "unavailable");
  assert.equal(outcome.payload.find((c) => c.channelId === CH_1).errorReason, "playlistNotFound");
  assert.equal(outcome.payload.find((c) => c.channelId === CH_2).status, "live");
  assert.equal(outcome.payload.find((c) => c.channelId === CH_2).videoId, "vidLIVE1234");
});

test("network timeout maps cleanly to unavailable with timeout errorReason and 504", async () => {
  const outcome = await refreshLiveStatuses({
    channelIds: [CH_1],
    previousPayload: null,
    checkedAt: NOW,
    apiKey: "test-key",
    searchFallbackEnabled: false,
    maxSearchFallbackPerRefresh: 0,
    fetchImpl: async () => {
      const err = new Error("timed out");
      err.name = "TimeoutError";
      throw err;
    },
  });
  assert.equal(outcome.anySucceeded, false);
  assert.equal(outcome.payload[0].status, "unavailable");
  assert.equal(outcome.payload[0].errorReason, "timeout");
  assert.equal(outcome.payload[0].upstreamStatus, 504);
});

test("search fallback re-verifies candidate through videos.list and rejects ended video", async () => {
  let verifiedVideosCalled = false;
  const { result } = await checkSingleChannel(CH_1, "UU_ONE", NOW, true, {
    apiKey: "test-key",
    fetchImpl: async (url) => {
      if (url.includes("/playlistItems?")) return jsonRes({ items: [] });
      if (url.includes("/search?")) {
        return jsonRes({ items: [{ id: { videoId: "endedVID123" }, snippet: { title: "Old" } }] });
      }
      if (url.includes("/videos?")) {
        verifiedVideosCalled = true;
        return jsonRes({
          items: [
            {
              id: "endedVID123",
              snippet: { liveBroadcastContent: "live" },
              status: { privacyStatus: "public", embeddable: true },
              liveStreamingDetails: {
                actualStartTime: "2026-12-23T01:00:00Z",
                actualEndTime: "2026-12-23T03:00:00Z",
              },
            },
          ],
        });
      }
      return jsonRes({ items: [] });
    },
  });
  assert.equal(verifiedVideosCalled, true);
  assert.equal(result.isLive, false);
  assert.equal(result.status, "offline");
});
