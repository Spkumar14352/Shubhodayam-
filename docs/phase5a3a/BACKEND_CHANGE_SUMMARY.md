# Backend Change Summary (Phase 5A.3-A)

## Modified & Added Files
- **Added:** `supabase/functions/live-status/discovery.ts` — pure TypeScript discovery engine (zero Deno globals, tested directly under Node 22).
- **Modified:** `supabase/functions/live-status/index.ts` — thin HTTP handler wired to `discovery.ts` with sanitized JSON logging and `X-Upstream-Error-Reason` header.
- **Modified:** `supabase/tests/backend_contracts.test.mjs` — updated `live-status` contract test to assert Phase 5A.3-A discovery invariants across both `index.ts` and `discovery.ts`.
- **Added:** `supabase/tests/live_status_discovery.test.mjs` — 12 behavioral tests executing `discovery.ts`.

## Database / Migration Impact
- **No new SQL migration required.** The existing `public.live_status_cache` table (`supabase/migrations/20261109000000_live_status_cache.sql`) stores `payload jsonb` with RLS enabled and no public policies. New optional fields (`embeddable`, `actualStartTime`, `actualEndTime`, `privacyStatus`, `liveBroadcastContent`, `errorReason`, `upstreamStatus`) are additive and backward-compatible inside `payload`.

## Backward-Compatible Response Item Schema
```json
{
  "channelId": "UCSzOZ97LOpU-_AVlGfmD4rQ",
  "isLive": true,
  "status": "live",
  "videoId": "abcDEF12345",
  "title": "Live Stream Title",
  "thumbnail": "https://i.ytimg.com/...",
  "checkedAt": "2026-12-23T12:00:00.000Z",
  "embeddable": true,
  "actualStartTime": "2026-12-23T06:00:00Z",
  "actualEndTime": null,
  "privacyStatus": "public",
  "liveBroadcastContent": "live",
  "errorReason": null,
  "upstreamStatus": null
}
```

## Optional Environment Variables (Supabase Edge Function Secrets)
| Variable | Default | Purpose |
|---|---|---|
| `YOUTUBE_API_KEY` | *(required)* | Server-side YouTube Data API v3 key (never shipped in Android) |
| `YOUTUBE_CHECK_CONCURRENCY` | `3` | Max concurrent channel playlist/video lookups |
| `YOUTUBE_TIMEOUT_MS` | `10000` | Per-request abort timeout to YouTube Data API |
| `YOUTUBE_ENABLE_SEARCH_FALLBACK` | `false` | Optional `search.list` fallback (re-verified via `videos.list`) |
| `YOUTUBE_SEARCH_FALLBACK_MAX_PER_REFRESH` | `2` | Quota guard for optional search fallback |
| `YOUTUBE_DAILY_UPSTREAM_LIMIT` | `120` | Global daily upstream refresh cap |

## Deployment Command (Not Executed — Supabase CLI / Live Credentials Unavailable in Container)
```bash
supabase functions deploy live-status --project-ref vdumcpaxmdgjzmfxeplu
```
After deployment, verify `YOUTUBE_API_KEY` is configured in Supabase Project Settings → Edge Functions → Secrets, and confirm YouTube Data API v3 is enabled in Google Cloud Console without Android-only/HTTP-referrer restrictions blocking Supabase server egress.
