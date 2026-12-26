# Pulse — Storyboard Live Stats Widget

An OLED-black Android home-screen widget and companion calendar app for **storyboard.directory**, paired with a lightweight Cloudflare Worker API (`sbd-pulse-api`) so no database or API keys ever touch the APK.

## What's Inside

- **`android/`** — Kotlin, Jetpack Compose app + **Jetpack Glance** home-screen widget:
  - **Small (2×2):** Today's signups, 24h visits, and a green `$` badge whenever someone pays today.
  - **Medium (4×2):** Top summary strip (`USERS · TODAY · CKOUT · REV`) above a 7-day activity calendar strip.
  - **Large (4×4):** Full month calendar grid. Each day cell shows activity dots — **white** = signup, **amber** = checkout, **green `$`** = paid — with today ringed. Tapping any day opens the app directly on that day.
  - **Companion App:** Interactive month calendar with spring-animated day expansion and haptic ticks, showing per-day events (first name/initials avatar, event type, WAT timestamp), visits, and the `gap` vs `stage` A/B pricing split.
  - **Security & Sync:** Endpoint URL and `PULSE_TOKEN` are pasted on first launch and stored in `EncryptedSharedPreferences`. WorkManager refreshes every 30 minutes (plus manual refresh in both the app and widget). Handles offline and `401` states gracefully.
- **`worker/`** — Standalone Cloudflare Worker (`sbd-pulse-api`) reading from the `storyboard-directory` D1 database, Cloudflare Web Analytics GraphQL, and Whop payments API (cached 10 minutes), bucketed by day in **Africa/Lagos (UTC+1)**.

---

## Install on Samsung Galaxy Z Flip

1. Open this repo's **Releases** page on your phone and download **`sbd-pulse.apk`**.
2. Tap the downloaded APK. If prompted, tap **Settings → Allow from this source** (install unknown apps) and confirm **Install**.
3. Open **Pulse** and paste your deployed Worker URL (e.g. `https://sbd-pulse-api.<your-subdomain>.workers.dev/pulse`) and your `PULSE_TOKEN`, then tap **Connect & Sync**.
4. Add the widget:
   - Long-press an empty spot on your home screen → **Widgets** → **Pulse** → **Pulse Calendar**.
   - Drag it onto your home screen and resize to **2×2**, **4×2**, or **4×4**.
   - *Cover screen (optional):* The widget declares `home_screen|keyguard` support; if you use Good Lock → MultiStar → I ♡ Galaxy Foldable, you can also pin it to the Flip cover screen.

---

## Deploy the Stats Worker (`worker/`)

No secrets are stored in this repository. Deploy once from your machine:

```bash
cd worker
npm install
npx wrangler login
```

### 1. Set Worker Secrets

Generate a strong random `PULSE_TOKEN` (for example with `openssl rand -hex 32`) and set the secrets:

```bash
# Required: bearer token the Android app sends in Authorization header
npx wrangler secret put PULSE_TOKEN

# Optional: Cloudflare read-only analytics token (returns visits: null if omitted)
npx wrangler secret put CF_ANALYTICS_TOKEN

# Optional: Whop API key for net revenue (returns revenue_usd_net: null if omitted)
npx wrangler secret put WHOP_API_KEY
```

#### Creating `CF_ANALYTICS_TOKEN` with minimal permissions
1. Go to **Cloudflare Dashboard → My Profile → API Tokens → Create Token → Create Custom Token**.
2. Name it `sbd-pulse-analytics-read`.
3. Under **Permissions**, add: **Account → Account Analytics → Read**.
4. Under **Account Resources**, scope it to **Include → Specific account** (your Storyboard account).
5. Create the token and paste it into `npx wrangler secret put CF_ANALYTICS_TOKEN`.

### 2. Deploy

```bash
npx wrangler deploy
```

### 3. Verify

```bash
curl -H "Authorization: Bearer <YOUR_PULSE_TOKEN>" \
  "https://sbd-pulse-api.<your-subdomain>.workers.dev/pulse?days=35"
```

---

## Local Android Build

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

Release APKs are signed via `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` environment variables (configured as GitHub Actions secrets in CI); local builds without those variables automatically fall back to debug signing.
