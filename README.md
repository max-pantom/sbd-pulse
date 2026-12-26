# Pulse — Personal Subscription Calendar & Widget

A light-mode, iOS-inspired Android subscription calendar app and home-screen widget. Everything stays **100% local on your phone** — no backend API or account required (network is used only to fetch & cache brand logos by domain).

## Features

- **Interactive Month Calendar (Light Mode):** Warm off-white canvas (`#F7F7F5`), crisp white cards, brand logo chips on renewal days, haptic ticks, and spring-animated day expansion.
- **Live Totals (NGN + USD):** Header displays **This Month**, **Next 7 Days**, and **Yearly Total** in naira first with USD in brackets (e.g. `₦55,800 ($40.00)`), using an editable USD → NGN rate in Settings (default `1 USD = ₦1,395`).
- **3 Light-Mode Home-Screen Widgets (Jetpack Glance):**
  - **Small (2×2):** Next upcoming charge (brand logo, service name, amount, and "in X days").
  - **Medium (4×2):** This month's total + the next 3 upcoming charges.
  - **Large (4×4):** Full month calendar with category-colored dots on renewal days; tap any day to open the app on that date.
- **Local-Only Storage & JSON Import:** Import a `subscriptions.json` file via Android's file picker, or add/edit/delete subscriptions manually.
- **Optional Day-Before Reminder:** Toggle a local notification in Settings to get alerted the day before any renewal.

---

## Install on Samsung Galaxy Z Flip

1. Open this repo's **Releases** page on your phone and download **`sbd-pulse.apk`** from the latest release.
2. Tap the APK to install (if prompted, enable **Allow from this source** for your browser/Files app).
3. **Import your subscriptions:**
   - Save your `subscriptions.json` file to your phone's **Downloads** folder.
   - Open **Pulse** → tap **Import JSON** (or the upload icon in the top bar) → pick `subscriptions.json`.
   - Your calendar, totals, and widgets populate immediately.
4. **Add the widget:**
   - Long-press your home screen → **Widgets** → **Pulse** → **Pulse Calendar**.
   - Resize to **2×2**, **4×2**, or **4×4**.

---

## `subscriptions.json` Schema

```json
{
  "version": 1,
  "usd_to_ngn_rate": 1395,
  "subscriptions": [
    {
      "id": "claude-pro",
      "service": "Claude",
      "plan": "Claude Pro",
      "domain": "claude.ai",
      "amount": 21.50,
      "currency": "USD",
      "cycle": "monthly",
      "latest_charge_date": "2026-12-02",
      "next_renewal_date": "2027-01-02",
      "category": "AI",
      "note": "Stripe"
    }
  ]
}
```

Supported categories: `AI`, `Dev`, `Media`, `Cloud`, `Design`, `Social`, `Other`. Supported currencies: `NGN`, `USD`, `EUR`, `GBP`.

---

## Local Build

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```
