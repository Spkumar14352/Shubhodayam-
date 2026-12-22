# Shubhodayam — Phase 3 Bug Register

| ID | Severity | Module | Summary | Status | Resolution / Notes |
| --- | --- | --- | --- | --- | --- |
| BUG-01 | High | Backend (`ai-proxy`) | `ai_response_cache` returned `200 HIT` before per-user/IP rate limiting ran | **FIXED** | `ai_read` minute limits now run before cache lookup; `ai_upstream` daily quotas run only on cache miss |
| BUG-02 | High | Android Security | Supabase Auth session tokens stored in plaintext SharedPreferences | **FIXED** | Implemented API 24+ Android Keystore AES-256-GCM `SecureSessionStorage` with one-time migration & plaintext wipe |
| BUG-03 | High | Privacy / Settings | `Translations.tr("privacy_policy_body")` key missing — dialog rendered literal key name | **FIXED** | Added full Telugu & English `privacy_policy_body` accurately disclosing all SDKs/services |
| BUG-04 | Medium | Home / News (D1) | Live headline click on Home opened News tab instead of selected article; sample fallback `readingNewsItem` never rendered | **FIXED** | Wired `onOpenRssArticle` -> `InAppArticleBrowserDialog` and added fallback news detail `AlertDialog` |
| BUG-05 | Medium | AI Features (D7) | No in-app AI content reporting UI/backend workflow; offline Pandit responses unlabeled | **FIXED** | Added `AiReportService`, `AiReportDialog`, `ai_content_reports` migration, `ai-proxy` `task: "report"`, and `Offline / Curated Guidance` badge |
| BUG-06 | Medium | GitHub Actions CI | Multiline YAML `packages` scalar broke `android-actions/setup-android@v4` in run `50306455509` | **FIXED (Remote CI Pending Push)** | Converted to single space-separated string with diagnostics and `if-no-files-found: warn` |
| BUG-07 | Low | Accessibility (D1) | Home `NewsHeadlineCard` bookmark `IconButton` used `.size(40.dp)` (< `48.dp`) | **FIXED** | Increased to `.size(48.dp)` |
| BUG-08 | Low | News (D5) | Duplicate RSS articles across feeds/fragments not deduplicated | **FIXED** | Added normalized link/guid/title deduplication in `NewsRepository.kt` |
| BUG-09 | Low | Privacy Copy | `device_storage_notice` claimed zero data transmission | **FIXED** | Updated Telugu & English copy to reflect optional network calls accurately |
| BUG-10 | Low | Backend Quotas | `cricket-proxy` & `live-status` double-counted minute rate limits on cache miss; redundant CASE branch in `consume_rate_limit`; no cleanup RPC | **FIXED (Migration Pending Apply)** | Added `checkRateLimits` option, simplified `consume_rate_limit`, added `cleanup_expired_backend_records()` |
| BUG-11 | Low | Compiler Warning | `HomeScreen.kt:1557` redundant null check warning | **FIXED** | Removed redundant `nextFest != null` check |
| BUG-12 | Low | Compiler Warning | `NumberWordsTool.kt:58` deprecated `LocalClipboardManager` | **OPEN (Deferred)** | Non-blocking deprecation warning; tracked for next Compose migration pass |
| BUG-13 | Medium | Live TV (D6) | 4 channels (`dd_yadagiri`, `hindu_dharmam`, `gemini_comedy`, `maa_gold`) lack official YouTube channel IDs | **OPEN (Owner Data)** | Handled cleanly via YouTube fallback UI; requires official verified channel IDs from owner |
| BUG-14 | Low | News Feeds (D5) | `NewsFeed.kt` carries `TODO: verify feeds` markers for live RSS feed availability | **OPEN (Operational)** | Requires live network/device validation against upstream publishers |
| BUG-15 | Info | Lint Warnings | 123 Lint warnings (mostly `UseKtx`: 41, `GradleDependency`: 31, `NewerVersionAvailable`: 10, `ModifierParameter`: 9, `HardcodedText`: 9, `UnusedResources`: 7) and 3 hints | **OPEN (Non-blocking)** | Zero Lint errors in both Debug and Release; dependency upgrades deferred to avoid destabilizing AGP `9.1.1` / Compose matrix |
