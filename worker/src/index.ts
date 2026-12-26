export interface Env {
  DB: D1Database;
  PULSE_TOKEN: string;
  CF_ANALYTICS_TOKEN?: string;
  WHOP_API_KEY?: string;
  CF_ACCOUNT_ID?: string;
  CF_SITE_TAG?: string;
  WHOP_COMPANY_ID?: string;
}

interface DayEvent {
  type: "signup" | "checkout" | "paid";
  label: string;
  time: string;
}

interface DayBucket {
  date: string;
  signups: number;
  checkouts: number;
  paid: number;
  visits: number | null;
  events: DayEvent[];
}

interface PulseResponse {
  generated_at: string;
  totals: {
    users: number;
    free: number;
    pro: number;
    studio: number;
    paying_external: number;
    revenue_usd_net: number | null;
  };
  today: {
    visits_24h: number | null;
    signups: number;
    checkouts: number;
    paid: number;
    mobile_pct: number | null;
  };
  ab: {
    gap: { views: number; checkouts: number; paid: number };
    stage: { views: number; checkouts: number; paid: number };
  };
  days: DayBucket[];
}

interface UserRow {
  id: string;
  email: string | null;
  name: string | null;
  plan: string | null;
  billing_cycle: string | null;
  created_at: string | number | null;
}

interface AbEventRow {
  visitor: string | null;
  variant: string | null;
  event: string | null;
  created_at: string | number | null;
}

interface WhopCacheEntry {
  fetchedAt: number;
  revenueUsdNet: number;
  paidEvents: { date: string; label: string; time: string }[];
}

const EXCLUDED_EMAILS = new Set([
  "metagravity0@gmail.com",
  "sample@example.com",
]);

const LAGOS_OFFSET_MS = 60 * 60 * 1000; // Africa/Lagos is permanently UTC+1
const WHOP_CACHE_TTL_MS = 10 * 60 * 1000; // 10 minutes

let whopCache: WhopCacheEntry | null = null;

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const aBytes = enc.encode(a);
  const bBytes = enc.encode(b);
  if (aBytes.length !== bBytes.length) return false;
  let diff = 0;
  for (let i = 0; i < aBytes.length; i++) {
    diff |= aBytes[i] ^ bBytes[i];
  }
  return diff === 0;
}

function parseTimestamp(raw: string | number | null | undefined): Date | null {
  if (raw === null || raw === undefined) return null;
  if (typeof raw === "number") {
    const ms = raw > 1e12 ? raw : raw * 1000;
    const d = new Date(ms);
    return Number.isNaN(d.getTime()) ? null : d;
  }
  const s = String(raw).trim();
  if (!s) return null;
  if (/^\d+$/.test(s)) {
    const n = Number(s);
    const ms = n > 1e12 ? n : n * 1000;
    const d = new Date(ms);
    return Number.isNaN(d.getTime()) ? null : d;
  }
  // SQLite DATETIME('now') format: "YYYY-MM-DD HH:MM:SS" (UTC)
  const normalized = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}/.test(s)
    ? s.replace(" ", "T") + (s.endsWith("Z") ? "" : "Z")
    : s;
  const d = new Date(normalized);
  return Number.isNaN(d.getTime()) ? null : d;
}

function toLagosDateKey(date: Date): string {
  return new Date(date.getTime() + LAGOS_OFFSET_MS).toISOString().slice(0, 10);
}

function buildDateRange(daysCount: number, now: Date): string[] {
  const todayLagosMs = now.getTime() + LAGOS_OFFSET_MS;
  const dates: string[] = [];
  for (let i = daysCount - 1; i >= 0; i--) {
    const d = new Date(todayLagosMs - i * 86_400_000);
    dates.push(d.toISOString().slice(0, 10));
  }
  return dates;
}

function extractFirstName(name: string | null | undefined): string {
  if (!name) return "Member";
  const cleaned = name.trim().replace(/\s+/g, " ");
  if (!cleaned || cleaned.includes("@")) return "Member";
  const first = cleaned.split(" ")[0];
  if (!first) return "Member";
  return first.length > 16 ? first.slice(0, 16) : first;
}

async function fetchCloudflareAnalytics(
  token: string | undefined,
  accountId: string,
  siteTag: string,
  startDate: string,
  now: Date
): Promise<{
  visitsByDay: Map<string, number> | null;
  visits24h: number | null;
  mobilePct: number | null;
}> {
  if (!token) {
    return { visitsByDay: null, visits24h: null, mobilePct: null };
  }

  try {
    const since24h = new Date(now.getTime() - 24 * 3600_000).toISOString();
    const untilNow = now.toISOString();
    // Start 1 day earlier in UTC to cover Lagos UTC+1 boundary cleanly
    const rangeStartUtc = new Date(new Date(startDate + "T00:00:00Z").getTime() - 86_400_000)
      .toISOString()
      .slice(0, 10);

    const query = `
      query PulseAnalytics($accountTag: string!, $siteTag: string!, $dateStart: Date!, $since24h: Time!, $untilNow: Time!) {
        viewer {
          accounts(filter: { accountTag: $accountTag }) {
            daily: rumPageloadEventsAdaptiveGroups(
              limit: 100
              filter: { siteTag: $siteTag, date_geq: $dateStart, bot: 0 }
            ) {
              sum { visits }
              dimensions { date }
            }
            last24h: rumPageloadEventsAdaptiveGroups(
              limit: 20
              filter: { siteTag: $siteTag, datetime_geq: $since24h, datetime_leq: $untilNow, bot: 0 }
            ) {
              sum { visits }
              dimensions { deviceType }
            }
          }
        }
      }
    `;

    const resp = await fetch("https://api.cloudflare.com/client/v4/graphql", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        query,
        variables: {
          accountTag: accountId,
          siteTag,
          dateStart: rangeStartUtc,
          since24h,
          untilNow,
        },
      }),
    });

    if (!resp.ok) {
      return { visitsByDay: null, visits24h: null, mobilePct: null };
    }

    const json = (await resp.json()) as {
      data?: {
        viewer?: {
          accounts?: Array<{
            daily?: Array<{ sum?: { visits?: number }; dimensions?: { date?: string } }>;
            last24h?: Array<{ sum?: { visits?: number }; dimensions?: { deviceType?: string } }>;
          }>;
        };
      };
      errors?: unknown[];
    };

    const account = json.data?.viewer?.accounts?.[0];
    if (!account) {
      return { visitsByDay: null, visits24h: null, mobilePct: null };
    }

    const visitsByDay = new Map<string, number>();
    for (const row of account.daily ?? []) {
      const d = row.dimensions?.date;
      const v = row.sum?.visits ?? 0;
      if (d) {
        visitsByDay.set(d, (visitsByDay.get(d) ?? 0) + v);
      }
    }

    let total24h = 0;
    let mobile24h = 0;
    for (const row of account.last24h ?? []) {
      const v = row.sum?.visits ?? 0;
      total24h += v;
      const dt = (row.dimensions?.deviceType ?? "").toLowerCase();
      if (dt === "mobile" || dt === "tablet") {
        mobile24h += v;
      }
    }

    const mobilePct = total24h > 0 ? Math.round((mobile24h / total24h) * 100) : 0;
    return { visitsByDay, visits24h: total24h, mobilePct };
  } catch {
    return { visitsByDay: null, visits24h: null, mobilePct: null };
  }
}

async function fetchWhopRevenue(
  apiKey: string | undefined,
  companyId: string
): Promise<WhopCacheEntry | null> {
  if (!apiKey) return null;

  const nowMs = Date.now();
  if (whopCache && nowMs - whopCache.fetchedAt < WHOP_CACHE_TTL_MS) {
    return whopCache;
  }

  try {
    let totalNet = 0;
    const paidEvents: { date: string; label: string; time: string }[] = [];
    let cursor: string | null = null;
    let pages = 0;

    while (pages < 10) {
      pages++;
      const url = new URL("https://api.whop.com/api/v1/payments");
      url.searchParams.set("company_id", companyId);
      url.searchParams.set("first", "100");
      if (cursor) url.searchParams.set("after", cursor);

      const resp = await fetch(url.toString(), {
        headers: {
          Authorization: `Bearer ${apiKey}`,
          Accept: "application/json",
        },
      });

      if (!resp.ok) {
        return whopCache;
      }

      const body = (await resp.json()) as {
        data?: Array<{
          status?: string;
          substatus?: string;
          amount_after_fees?: number | string | null;
          usd_total?: number | string | null;
          paid_at?: string | number | null;
          created_at?: string | number | null;
          user?: { name?: string | null; username?: string | null } | null;
        }>;
        page_info?: { end_cursor?: string | null; has_next_page?: boolean };
      };

      for (const p of body.data ?? []) {
        const status = (p.status ?? "").toLowerCase();
        const substatus = (p.substatus ?? "").toLowerCase();
        if (status === "paid" && substatus !== "refunded") {
          const net = Number(p.amount_after_fees ?? 0);
          if (!Number.isNaN(net) && net > 0) {
            totalNet += net;
            const dt = parseTimestamp(p.paid_at ?? p.created_at);
            if (dt) {
              const label = extractFirstName(p.user?.name ?? p.user?.username ?? "Pro");
              paidEvents.push({
                date: toLagosDateKey(dt),
                label,
                time: dt.toISOString(),
              });
            }
          }
        }
      }

      if (body.page_info?.has_next_page && body.page_info.end_cursor) {
        cursor = body.page_info.end_cursor;
      } else {
        break;
      }
    }

    const entry: WhopCacheEntry = {
      fetchedAt: nowMs,
      revenueUsdNet: Math.round(totalNet * 100) / 100,
      paidEvents,
    };
    whopCache = entry;
    return entry;
  } catch {
    return whopCache;
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return Response.json({ ok: true, service: "sbd-pulse-api" });
    }

    if (request.method !== "GET" || url.pathname !== "/pulse") {
      return Response.json({ error: "Not found" }, { status: 404 });
    }

    const authHeader = request.headers.get("Authorization") ?? "";
    const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!env.PULSE_TOKEN || !token || !timingSafeEqual(token, env.PULSE_TOKEN)) {
      return Response.json(
        { error: "Unauthorized" },
        { status: 401, headers: { "Cache-Control": "no-store" } }
      );
    }

    const rawDays = Number(url.searchParams.get("days") ?? "35");
    const daysCount = Number.isFinite(rawDays)
      ? Math.max(1, Math.min(90, Math.floor(rawDays)))
      : 35;

    const now = new Date();
    const dateRange = buildDateRange(daysCount, now);
    const todayKey = dateRange[dateRange.length - 1];
    const startDate = dateRange[0];

    const accountId = env.CF_ACCOUNT_ID ?? "984fbba8b6922ef1a3651b8725610317";
    const siteTag = env.CF_SITE_TAG ?? "9791a4a5f7a2439e940d9e00f727b336";
    const companyId = env.WHOP_COMPANY_ID ?? "biz_TJGjrdKfpo0WQP";

    const [usersResult, abResult, cfStats, whopStats] = await Promise.all([
      env.DB.prepare(
        "SELECT id, email, name, plan, billing_cycle, created_at FROM users"
      ).all<UserRow>(),
      env.DB.prepare(
        "SELECT visitor, variant, event, created_at FROM ab_events"
      ).all<AbEventRow>(),
      fetchCloudflareAnalytics(env.CF_ANALYTICS_TOKEN, accountId, siteTag, startDate, now),
      fetchWhopRevenue(env.WHOP_API_KEY, companyId),
    ]);

    const buckets = new Map<string, DayBucket>();
    for (const d of dateRange) {
      buckets.set(d, {
        date: d,
        signups: 0,
        checkouts: 0,
        paid: 0,
        visits: cfStats.visitsByDay ? (cfStats.visitsByDay.get(d) ?? 0) : null,
        events: [],
      });
    }

    let totalUsers = 0;
    let totalFree = 0;
    let totalPro = 0;
    let totalStudio = 0;
    let payingExternal = 0;

    for (const u of usersResult.results ?? []) {
      const email = (u.email ?? "").trim().toLowerCase();
      if (email && EXCLUDED_EMAILS.has(email)) continue;

      totalUsers++;
      const plan = (u.plan ?? "free").trim().toLowerCase();
      if (plan === "pro") {
        totalPro++;
        payingExternal++;
      } else if (plan === "studio") {
        totalStudio++;
        payingExternal++;
      } else {
        totalFree++;
      }

      const dt = parseTimestamp(u.created_at);
      if (dt) {
        const key = toLagosDateKey(dt);
        const bucket = buckets.get(key);
        if (bucket) {
          bucket.signups++;
          bucket.events.push({
            type: "signup",
            label: extractFirstName(u.name),
            time: dt.toISOString(),
          });
        }
      }
    }

    // Track distinct visitors per variant for A/B summary and per day for checkouts/paid
    const abVisitors = {
      gap: { views: new Set<string>(), checkouts: new Set<string>(), paid: new Set<string>() },
      stage: { views: new Set<string>(), checkouts: new Set<string>(), paid: new Set<string>() },
    };
    const dayCheckoutVisitors = new Map<string, Set<string>>();
    const dayPaidVisitors = new Map<string, Set<string>>();

    for (const row of abResult.results ?? []) {
      const visitor = (row.visitor ?? "").trim();
      const variant = (row.variant ?? "").trim().toLowerCase();
      const event = (row.event ?? "").trim().toLowerCase();
      const dt = parseTimestamp(row.created_at);

      if (visitor && (variant === "gap" || variant === "stage")) {
        if (event === "view" || event === "popup_view") {
          abVisitors[variant].views.add(visitor);
        } else if (event === "checkout") {
          abVisitors[variant].checkouts.add(visitor);
        } else if (event === "paid") {
          abVisitors[variant].paid.add(visitor);
        }
      }

      if (!dt) continue;
      const key = toLagosDateKey(dt);
      const bucket = buckets.get(key);
      if (!bucket) continue;

      const visitorKey = visitor || dt.toISOString();
      if (event === "checkout") {
        let seen = dayCheckoutVisitors.get(key);
        if (!seen) {
          seen = new Set<string>();
          dayCheckoutVisitors.set(key, seen);
        }
        if (!seen.has(visitorKey)) {
          seen.add(visitorKey);
          bucket.checkouts++;
          const variantTag = variant ? variant.toUpperCase() : "PRO";
          bucket.events.push({
            type: "checkout",
            label: `Checkout (${variantTag})`,
            time: dt.toISOString(),
          });
        }
      } else if (event === "paid") {
        let seen = dayPaidVisitors.get(key);
        if (!seen) {
          seen = new Set<string>();
          dayPaidVisitors.set(key, seen);
        }
        if (!seen.has(visitorKey)) {
          seen.add(visitorKey);
          bucket.paid++;
          bucket.events.push({
            type: "paid",
            label: "Pro",
            time: dt.toISOString(),
          });
        }
      }
    }

    // Merge Whop paid events for days where D1 ab_events didn't already record a paid event
    if (whopStats) {
      for (const pe of whopStats.paidEvents) {
        const bucket = buckets.get(pe.date);
        if (bucket && bucket.paid === 0) {
          bucket.paid++;
          bucket.events.push({
            type: "paid",
            label: pe.label,
            time: pe.time,
          });
        }
      }
    }

    const days = dateRange.map((d) => {
      const bucket = buckets.get(d)!;
      bucket.events.sort((a, b) => b.time.localeCompare(a.time));
      return bucket;
    });

    const todayBucket = buckets.get(todayKey)!;

    const payload: PulseResponse = {
      generated_at: now.toISOString(),
      totals: {
        users: totalUsers,
        free: totalFree,
        pro: totalPro,
        studio: totalStudio,
        paying_external: payingExternal,
        revenue_usd_net: whopStats ? whopStats.revenueUsdNet : null,
      },
      today: {
        visits_24h: cfStats.visits24h,
        signups: todayBucket.signups,
        checkouts: todayBucket.checkouts,
        paid: todayBucket.paid,
        mobile_pct: cfStats.mobilePct,
      },
      ab: {
        gap: {
          views: abVisitors.gap.views.size,
          checkouts: abVisitors.gap.checkouts.size,
          paid: abVisitors.gap.paid.size,
        },
        stage: {
          views: abVisitors.stage.views.size,
          checkouts: abVisitors.stage.checkouts.size,
          paid: abVisitors.stage.paid.size,
        },
      },
      days,
    };

    return Response.json(payload, {
      headers: {
        "Cache-Control": "no-store",
      },
    });
  },
};
