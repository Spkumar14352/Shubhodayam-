# Production API, Backend Proxy & Security Configuration

## 1. Architecture Overview (Zero Private Keys & Zero Static Secrets in APK)

All provider API keys (**Gemini**, **CricketData**, **YouTube Data API**) remain **exclusively** in Supabase Edge Function backend secrets. Release APK/AAB builds (`app/build.gradle.kts`) unconditionally set `BuildConfig.GEMINI_API_KEY`, `BuildConfig.CRICKET_API_KEY`, and `BuildConfig.YOUTUBE_API_KEY` to `""`.

```text
Android App (com.spk.shubhodaya)
  │
  ├─► Offline / Unconfigured Mode (all .env proxy vars blank):
  │     Curated offline fallbacks (AI Pandit, Baby Names, Greetings,
  │     Invitations), Sample/Cached Cricket & News, Watch-on-YouTube Live TV.
  │     Zero network calls or placeholder URLs required.
  │
  └─► Connected Production Mode (HTTPS SUPABASE_URL + SUPABASE_ANON_KEY + *_PROXY_URL):
        1. SupabaseSessionProvider obtains & refreshes a per-install
           Supabase Auth session JWT (/auth/v1/signup, /auth/v1/token).
        2. Calls Supabase Edge Functions with:
             Authorization: Bearer <per-user session JWT>
             apikey: <public SUPABASE_ANON_KEY>
        3. Edge Functions verify JWT (verify_jwt = true + auth.getUser(jwt)),
           optional cryptographic Firebase App Check / Play Integrity token,
           atomic rate limits & daily quotas, and call upstream APIs with
           backend-only secrets.
```

> **Security Rule on Static Tokens:** Static tokens embedded in Android `BuildConfig` (such as `x-app-client-token`) are easily extracted from APK bytecode and are **never** used or accepted as production authentication.

---

## 2. Backend Edge Functions (`supabase/`)

| Component | Purpose | Auth, Rate Limit, Quota & Cache Controls |
| --- | --- | --- |
| `supabase/config.toml` | Gateway configuration | Sets `verify_jwt = true` on `live-status`, `ai-proxy`, and `cricket-proxy`. |
| `supabase/functions/_shared/security.ts` | Shared security middleware | Verifies `Authorization: Bearer <jwt>` via `supabase.auth.getUser(jwt)` (rejects static/anon tokens `401`); verifies optional `X-Firebase-AppCheck` RS256 JWKS attestation if `FIREBASE_PROJECT_NUMBER` is set; enforces atomic per-user + per-IP sliding rate limits & daily quotas; scrubs errors (`Cache-Control: no-store`). |
| `supabase/functions/ai-proxy/index.ts` | Gemini `gemini-2.5-flash` proxy (`pandit`, `baby_names`, `greeting`, `invitation`) | `POST` JSON (`<= 8 KB`), strict schema/allowlist validation, SHA-256 `ai_response_cache` (`24h` `baby_names`, `12h` `greeting`; private Q&A/invitations uncached), `15/min` per user & `30/min` per IP, `40/day` per user & `2000/day` global caps, `15s` timeout, safe `429`/`502` responses. |
| `supabase/functions/cricket-proxy/index.ts` | CricketData live scores proxy | `GET` without query params, `12/min` per user & `30/min` per IP, `80/day` global upstream cap protecting CricAPI free quota, `5-minute` Postgres `cricket_cache` (`X-Cache: HIT/MISS/STALE`), `12s` timeout, stale cache fallback on `429`/outage. |
| `supabase/functions/live-status/index.ts` | YouTube live channel checker | Preserves the server-side 11-channel `CHANNEL_IDS` allowlist, `10-minute` `live_status_cache`, and stale fallback; adds mandatory user JWT auth, `12/min` user & `30/min` IP rate limits, `120/day` global YouTube quota guard, and `12s` fetch timeouts. |
| `supabase/migrations/20261218000000_proxy_cache_and_rate_limits.sql` | Database state & atomic RPCs | Creates RLS-protected `cricket_cache`, `ai_response_cache`, `api_rate_limits`, `api_daily_quotas` plus `service_role`-only `consume_rate_limit(...)` and `consume_daily_quota(...)` RPCs. |

---

## 3. Exact Backend Deployment Instructions & Secret Names

### Step 1: Install & Link Supabase CLI
```bash
npm install -g supabase
supabase login
supabase link --project-ref <YOUR_SUPABASE_PROJECT_REF>
```

### Step 2: Enable Anonymous Auth in Supabase Dashboard
In **Supabase Dashboard → Authentication → Providers / Settings**:
1. Enable **Allow anonymous sign-ins** (required so Android installs obtain short-lived per-user JWTs via `/auth/v1/signup` without forcing a mandatory login wall).
2. Review Auth rate limits (default sign-up/token refresh protections).

### Step 3: Push Database Migrations
```bash
supabase db push
```
This applies:
- `supabase/migrations/20261109000000_live_status_cache.sql`
- `supabase/migrations/20261218000000_proxy_cache_and_rate_limits.sql`

### Step 4: Set Required & Optional Backend Secrets
`SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` are injected automatically by Supabase Edge Runtime. Set your provider keys strictly as backend secrets:

**Required Provider Secrets:**
```bash
supabase secrets set \
  GEMINI_API_KEY="<your-gemini-api-key>" \
  CRICKET_API_KEY="<your-cricapi-key>" \
  YOUTUBE_API_KEY="<your-youtube-data-api-v3-key>"
```

**Optional Tuning & Play Integrity / App Check Secrets:**
```bash
# Enforce Firebase App Check / Play Integrity RS256 verification on X-Firebase-AppCheck header:
supabase secrets set FIREBASE_PROJECT_NUMBER="<your-numeric-firebase-project-number>"

# Optional rate limit and daily quota overrides (defaults shown):
supabase secrets set \
  AI_RATE_LIMIT_USER_PER_MIN="15" \
  AI_RATE_LIMIT_IP_PER_MIN="30" \
  AI_DAILY_USER_LIMIT="40" \
  AI_DAILY_GLOBAL_LIMIT="2000" \
  CRICKET_RATE_LIMIT_USER_PER_MIN="12" \
  CRICKET_RATE_LIMIT_IP_PER_MIN="30" \
  CRICKET_DAILY_UPSTREAM_LIMIT="80" \
  LIVE_STATUS_RATE_LIMIT_USER_PER_MIN="12" \
  LIVE_STATUS_RATE_LIMIT_IP_PER_MIN="30" \
  YOUTUBE_DAILY_UPSTREAM_LIMIT="120"
```

### Step 5: Deploy the Three Edge Functions
```bash
supabase functions deploy live-status
supabase functions deploy cricket-proxy
supabase functions deploy ai-proxy
```
*(Because `supabase/config.toml` sets `verify_jwt = true` for all three functions, gateway JWT verification is active immediately upon deployment.)*

---

## 4. Android Client Configuration & Offline Development

Leave backend variables **blank** during local development — **no placeholder or fabricated URLs are needed** (see `.env.example`).

| Client Variable | Purpose | When Left Blank (`""`) | Release APK Behavior |
| --- | --- | --- | --- |
| `SUPABASE_URL` | Your `https://<project-ref>.supabase.co` URL | `SupabaseSessionProvider` returns `null` with 0 network calls | Included if configured |
| `SUPABASE_ANON_KEY` | Public Supabase publishable/anon key (used solely to initiate per-install `/auth/v1/signup` sessions) | Offline fallback active | Included if configured |
| `LIVE_STATUS_URL` | Deployed `https://<ref>.supabase.co/functions/v1/live-status` | Live TV lists all channels with "Watch on YouTube" (`LiveSource.NONE`) | Included if configured |
| `AI_PROXY_URL` | Deployed `https://<ref>.supabase.co/functions/v1/ai-proxy` | AI Pandit, Baby Names, Greetings & Invitations use curated offline fallbacks | Included if configured |
| `CRICKET_PROXY_URL` | Deployed `https://<ref>.supabase.co/functions/v1/cricket-proxy` | Live Cricket uses cached/sample scores (`CricketResult.MissingApiKey`) | Included if configured |
| `GEMINI_API_KEY`, `CRICKET_API_KEY`, `YOUTUBE_API_KEY` | Optional local debug-only overrides | Ignored if blank | **Unconditionally stripped to `""`** in `BuildConfig` |
| `ADMOB_*` | Google Mobile Ads inventory | Debug uses Google test IDs exclusively; release disables ads if unset | Preserves configured production AdMob IDs |

---

## 5. Transport, WebView & Log Security

- **Strict HTTPS (`network_security_config.xml`):** `cleartextTrafficPermitted="false"` applies app-wide; `RadioRepository`, `SupabaseSessionProvider`, `LiveStatusRepository`, `CricketRepository`, and AI services reject `http://` or malformed URLs.
- **In-App News Browser (`NewsScreen.kt`):** Sanitizes schemes (`https://`/`http://` only), disables local file/content access, and handles renderer crashes (`onRenderProcessGone`).
- **Log Hygiene:** Services log only HTTP status codes and exception class names — never bearer JWTs, API keys, or sensitive payloads.
- **Backup Exclusion (`backup_rules.xml` / `data_extraction_rules.xml`):** Restricts cloud backup strictly to `shubhodaya_user_prefs.xml`.
