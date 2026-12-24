# Channel Verification Report (Phase 5A.3-A)

No channel IDs or streaming URLs were invented. All 11 configured IDs were checked against public web registry/channel references, and `supabase/functions/live-status/index.ts` `CHANNEL_IDS` stays strictly synchronized with `ChannelsData.enabledChannels` (enforced by automated contract test).

| ID | Channel Name | Category | YouTube Channel ID | Status | Verification Source / Note |
|---|---|---|---|---|---|
| `bhakthi_tv` | Bhakthi TV | Devotional | `UCSzOZ97LOpU-_AVlGfmD4rQ` | **Enabled & Verified** | Confirmed `@bhakthitv` (NexLev) |
| `svbc_ttd` | SVBC TTD Live | Devotional | `UCS2Y83GD-fc7qqgNW5uj41g` | **Enabled & Verified** | Confirmed SVBC TTD (NexLev, Stotranidhi) |
| `tv9_telugu` | TV9 Telugu | Telugu News | `UCPXTXMecYqnRKNdqdVOGSFg` | **Enabled & Verified** | Confirmed `@TV9TeluguLive` (YouTube, NexLev) |
| `ntv_telugu` | NTV Telugu | Telugu News | `UCumtYpCY26F6Jr3satUgMvA` | **Enabled & Verified** | Confirmed `@NTVTeluguLive` (YouTube) |
| `abn_andhrajyothy` | ABN Andhra Jyothi | Telugu News | `UC_2irx_BQR7RsBKmUV9fePQ` | **Enabled & Verified** | Confirmed `@abntelugutv` (NexLev) |
| `v6_news` | V6 News | Telugu News | `UCDCMjD1XIAsCZsYHNMGVcog` | **Enabled & Verified** | Confirmed `@V6NewsTelugu` (NexLev) |
| `sakshi_tv` | Sakshi TV | Telugu News | `UCQ_FATLW83q-4xJ2fsi8qAw` | **Enabled & Verified** | Confirmed `@SakshiTVLIVE` (NexLev) |
| `dd_india` | DD India Live | National News | `UCGDQNvybfDDeGTf4GtigXaw` | **Enabled & Verified** | Confirmed DD India (PIB.gov.in) |
| `sansad_tv` | Sansad TV | National News | `UCISgnSNwqQ2i8lhCun3KtQg` | **Enabled & Verified** | Confirmed Sansad TV (YouTube) |
| `ndtv_india` | NDTV India | National News | `UC9CYT9gSNLevX5ey2_6CK0Q` | **Enabled & Verified** | Confirmed NDTV India (YouTube) |
| `etv_cinema` | ETV Cinema | Entertainment | `UC3Dvbf4eEov7YORy5nEioTA` | **Enabled & Verified** | Confirmed ETV Cinema (YouTube, Wikidata) |
| `dd_yadagiri` | DD Yadagiri Devotional | Devotional | *(empty)* | **Disabled** | Handle `@DoordarshanYADAGIRI` located; official `UC...` ID not yet verified via YouTube API |
| `hindu_dharmam` | Hindu Dharmam TV | Devotional | *(empty)* | **Disabled** | Handle `@HinduDharmam` located; official `UC...` ID not yet verified via YouTube API |
| `gemini_comedy` | Gemini Comedy | Entertainment | *(empty)* | **Disabled** | Official `UC...` ID not configured |
| `maa_gold` | Star Maa Gold | Entertainment | *(empty)* | **Disabled** | Official `UC...` ID not configured |

## Totals
- Total catalogue entries: **15**
- Enabled & verified (active in Live TV, Home preview, and `live-status` Edge Function): **11**
- Disabled & excluded from UI lists: **4**

## Runtime Re-Verification Safeguard
At runtime, `live-status` runs a batched `channels.list?part=contentDetails,status&id=...` check before calling `playlistItems.list`. Any channel not returned by YouTube is marked `status: "unavailable"` with `errorReason: "channelNotFound"` (`upstreamStatus: 404`) rather than issuing repeated invalid playlist requests.
