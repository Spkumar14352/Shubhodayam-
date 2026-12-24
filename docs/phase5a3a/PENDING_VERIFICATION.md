# Pending External & Device Verification (Phase 5A.3-A)

The following items **could not be executed** inside this cloud build container because no physical Android device, emulator, Supabase CLI deploy credentials, or live YouTube Data API key are available here. They are **NOT** claimed as passed.

## 1. Supabase Deployment & Live YouTube API Audit
1. **Deploy updated Edge Function:**
   ```bash
   supabase functions deploy live-status --project-ref vdumcpaxmdgjzmfxeplu
   ```
2. **Verify `YOUTUBE_API_KEY` secret in Supabase:**
   - Confirm the key is valid (not expired/deleted), YouTube Data API v3 is enabled in Google Cloud Console, and API key restrictions allow server-side egress (not restricted to Android package/SHA-1 or HTTP referrer).
3. **Check sanitized Edge Function logs after first authenticated `GET /functions/v1/live-status` call:**
   - Confirm `X-Cache: MISS` and `X-Fetched-At` are returned.
   - If any error occurs, inspect `X-Upstream-Error-Reason` and structured log `event: "live_status_refresh_degraded"` to see the exact sanitized YouTube reason code (confirm the 88 HTTP 400 loop is eliminated).
4. **Verify live responses against the 11 enabled channels** — confirm whether any enabled channel returns `channelNotFound` or `embeddable: false`.

## 2. Optional Unconfigured Channels
If you want to enable any of the 4 disabled channels, resolve their exact `UC...` IDs via YouTube Data API (`channels.list?forHandle=...`) before enabling them in both `Channel.kt` and `supabase/functions/live-status/index.ts`:
- `dd_yadagiri` (`@DoordarshanYADAGIRI`)
- `hindu_dharmam` (`@HinduDharmam`)
- `gemini_comedy`
- `maa_gold`

## 3. Physical Android Device QA Checklist
Install `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `f8d0ff379d58880b3b7fa4bd4470be1aa25d72784f29917312057a79d7e41d60`) and verify:
- [ ] **Live Now** tab loads by default and shows only currently live, verified channels (zero offline/unconfigured entries).
- [ ] **All Channels** tab shows exactly 11 enabled channels with accurate Live / Offline / Unavailable / Restricted badges.
- [ ] **Favorites** tab persists toggled stars and filters correctly.
- [ ] Search filters across English names, Telugu names, and categories.
- [ ] Pull-to-refresh and header Refresh update the `Verified ...` timestamp without blanking the list.
- [ ] Selecting an embeddable live channel initializes the YouTube player, displays `PLAYING` only after playback starts, and switches cleanly to another live channel.
- [ ] Fullscreen toggle expands smoothly and system Back exits fullscreen cleanly.
- [ ] Non-embeddable channels (or error `101/150/152/153`) show **Watch on YouTube** and open the YouTube app or browser.
- [ ] Airplane mode / timeout displays honest error state with Retry and Watch on YouTube.
- [ ] Both Telugu and English UI modes render cleanly without truncation.
