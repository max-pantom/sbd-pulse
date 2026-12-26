package directory.storyboard.pulse.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

enum class BillingCycle(val wire: String, val label: String) {
    MONTHLY("monthly", "Monthly"),
    YEARLY("yearly", "Yearly");

    companion object {
        fun fromWire(value: String?): BillingCycle = when (value?.trim()?.lowercase(Locale.US)) {
            "yearly", "annual", "annually" -> YEARLY
            else -> MONTHLY
        }
    }
}

enum class SubCategory(val label: String, val accentHex: Long) {
    AI("AI", 0xFF5B5CE6),
    DEV("Dev", 0xFF2563EB),
    MEDIA("Media", 0xFFE11D48),
    CLOUD("Cloud", 0xFF0284C7),
    DESIGN("Design", 0xFF9333EA),
    SOCIAL("Social", 0xFF059669),
    OTHER("Other", 0xFFD97706);

    companion object {
        fun fromWire(value: String?): SubCategory {
            val norm = value?.trim()?.uppercase(Locale.US) ?: return OTHER
            return entries.firstOrNull { it.name == norm || it.label.uppercase(Locale.US) == norm } ?: OTHER
        }
    }
}

data class Subscription(
    val id: String = UUID.randomUUID().toString(),
    val service: String,
    val plan: String = "",
    val domain: String = "",
    val amount: Double,
    val currency: String = "NGN",
    val cycle: BillingCycle = BillingCycle.MONTHLY,
    val latestChargeDate: String = "",
    val nextRenewalDate: String,
    val category: SubCategory = SubCategory.OTHER,
    val note: String = ""
) {
    val parsedNextDate: LocalDate?
        get() = runCatching { LocalDate.parse(nextRenewalDate.trim()) }.getOrNull()
}

data class UpcomingCharge(
    val subscription: Subscription,
    val chargeDate: LocalDate,
    val daysUntil: Long
)

object RenewalMath {
    const val DEFAULT_USD_TO_NGN = 1395.0
    private const val EUR_TO_USD = 1.08
    private const val GBP_TO_USD = 1.27

    fun toNgn(amount: Double, currency: String, usdToNgnRate: Double): Double {
        val rate = if (usdToNgnRate > 0) usdToNgnRate else DEFAULT_USD_TO_NGN
        return when (currency.trim().uppercase(Locale.US)) {
            "NGN", "₦" -> amount
            "USD", "$" -> amount * rate
            "EUR", "€" -> amount * EUR_TO_USD * rate
            "GBP", "£" -> amount * GBP_TO_USD * rate
            else -> amount * rate
        }
    }

    fun monthlyEquivalentNgn(sub: Subscription, usdToNgnRate: Double): Double {
        val ngn = toNgn(sub.amount, sub.currency, usdToNgnRate)
        return if (sub.cycle == BillingCycle.YEARLY) ngn / 12.0 else ngn
    }

    /** Returns the renewal date falling inside [month], if any. */
    fun renewalDateInMonth(sub: Subscription, month: YearMonth): LocalDate? {
        val anchor = sub.parsedNextDate ?: return null
        return when (sub.cycle) {
            BillingCycle.MONTHLY -> {
                val day = minOf(anchor.dayOfMonth, month.lengthOfMonth())
                month.atDay(day)
            }
            BillingCycle.YEARLY -> {
                if (anchor.month == month.month) {
                    val day = minOf(anchor.dayOfMonth, month.lengthOfMonth())
                    month.atDay(day)
                } else null
            }
        }
    }

    /** Returns the next upcoming renewal date on or after [today]. */
    fun nextOccurrenceOnOrAfter(sub: Subscription, today: LocalDate): LocalDate? {
        var candidate = sub.parsedNextDate ?: return null
        if (!candidate.isBefore(today)) return candidate
        var guard = 0
        while (candidate.isBefore(today) && guard < 120) {
            candidate = when (sub.cycle) {
                BillingCycle.MONTHLY -> candidate.plusMonths(1)
                BillingCycle.YEARLY -> candidate.plusYears(1)
            }
            guard++
        }
        return candidate
    }

    fun upcomingCharges(subs: List<Subscription>, today: LocalDate): List<UpcomingCharge> {
        return subs.mapNotNull { sub ->
            val next = nextOccurrenceOnOrAfter(sub, today) ?: return@mapNotNull null
            UpcomingCharge(sub, next, ChronoUnit.DAYS.between(today, next))
        }.sortedWith(compareBy<UpcomingCharge> { it.chargeDate }.thenByDescending { it.subscription.amount })
    }

    fun mapMonthCharges(subs: List<Subscription>, month: YearMonth): Map<LocalDate, List<Subscription>> {
        val map = mutableMapOf<LocalDate, MutableList<Subscription>>()
        for (sub in subs) {
            val d = renewalDateInMonth(sub, month) ?: continue
            map.getOrPut(d) { mutableListOf() }.add(sub)
        }
        return map
    }

    fun monthTotalNgn(subs: List<Subscription>, month: YearMonth, usdToNgnRate: Double): Double {
        return subs.sumOf { sub ->
            if (renewalDateInMonth(sub, month) != null) toNgn(sub.amount, sub.currency, usdToNgnRate) else 0.0
        }
    }

    fun upcoming7DaysTotalNgn(subs: List<Subscription>, today: LocalDate, usdToNgnRate: Double): Double {
        return upcomingCharges(subs, today)
            .filter { it.daysUntil in 0..7 }
            .sumOf { toNgn(it.subscription.amount, it.subscription.currency, usdToNgnRate) }
    }

    fun yearlyTotalNgn(subs: List<Subscription>, usdToNgnRate: Double): Double {
        return subs.sumOf { sub ->
            val ngn = toNgn(sub.amount, sub.currency, usdToNgnRate)
            if (sub.cycle == BillingCycle.MONTHLY) ngn * 12.0 else ngn
        }
    }

    fun formatNgnWithUsd(ngn: Double, usdToNgnRate: Double): String {
        val rate = if (usdToNgnRate > 0) usdToNgnRate else DEFAULT_USD_TO_NGN
        val ngnInt = ngn.roundToLong()
        val usd = ngn / rate
        val nf = NumberFormat.getIntegerInstance(Locale.US)
        val usdStr = if (usd >= 100.0 || usd == 0.0) {
            "$" + nf.format(usd.roundToLong())
        } else {
            String.format(Locale.US, "$%.2f", usd)
        }
        return "₦" + nf.format(ngnInt) + " (" + usdStr + ")"
    }

    fun formatNgnCompact(ngn: Double): String {
        val nf = NumberFormat.getIntegerInstance(Locale.US)
        return "₦" + nf.format(ngn.roundToLong())
    }

    fun formatNative(amount: Double, currency: String): String {
        val cur = currency.trim().uppercase(Locale.US)
        val nfInt = NumberFormat.getIntegerInstance(Locale.US)
        val isWhole = amount == amount.roundToLong().toDouble()
        return when (cur) {
            "NGN", "₦" -> "₦" + nfInt.format(amount.roundToLong())
            "USD", "$" -> if (isWhole) "$" + nfInt.format(amount.roundToLong()) else String.format(Locale.US, "$%.2f", amount)
            "EUR", "€" -> if (isWhole) "€" + nfInt.format(amount.roundToLong()) else String.format(Locale.US, "€%.2f", amount)
            "GBP", "£" -> if (isWhole) "£" + nfInt.format(amount.roundToLong()) else String.format(Locale.US, "£%.2f", amount)
            else -> String.format(Locale.US, "%.2f %s", amount, cur)
        }
    }

    fun formatDaysUntil(days: Long): String = when {
        days <= 0L -> "Today"
        days == 1L -> "Tomorrow"
        else -> "in " + days + "d"
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "?"
        val a = parts[0].first().uppercaseChar()
        val b = if (parts.size > 1) parts[1].first().uppercaseChar() else parts[0].drop(1).firstOrNull()?.uppercaseChar()
        return if (b != null && b.isLetterOrDigit()) "$a$b" else "$a"
    }
}

object SubscriptionJsonCodec {
    fun parseImport(raw: String): Pair<List<Subscription>, Double?> {
        val trimmed = raw.trim()
        val (arr, rate) = if (trimmed.startsWith("[")) {
            JSONArray(trimmed) to null
        } else {
            val root = JSONObject(trimmed)
            val r = if (root.has("usd_to_ngn_rate") && !root.isNull("usd_to_ngn_rate")) {
                root.optDouble("usd_to_ngn_rate").takeIf { it > 0 }
            } else null
            (root.optJSONArray("subscriptions") ?: JSONArray()) to r
        }
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val service = o.optString("service", "").ifBlank { o.optString("name", "") }.trim()
                val amount = o.optDouble("amount", Double.NaN)
                val nextDate = o.optString("next_renewal_date", "").ifBlank { o.optString("nextDate", "") }.trim()
                if (service.isBlank() || amount.isNaN() || nextDate.isBlank()) continue
                add(
                    Subscription(
                        id = o.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        service = service,
                        plan = o.optString("plan", "").trim(),
                        domain = o.optString("domain", "").trim(),
                        amount = amount,
                        currency = o.optString("currency", "NGN").trim().uppercase(Locale.US),
                        cycle = BillingCycle.fromWire(o.optString("cycle", "monthly")),
                        latestChargeDate = o.optString("latest_charge_date", "").trim(),
                        nextRenewalDate = nextDate,
                        category = SubCategory.fromWire(o.optString("category", "Other")),
                        note = o.optString("note", "").trim()
                    )
                )
            }
        }
        return list to rate
    }

    fun encode(subs: List<Subscription>, usdToNgnRate: Double): String {
        val arr = JSONArray()
        for (s in subs) {
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("service", s.service)
                put("plan", s.plan)
                put("domain", s.domain)
                put("amount", s.amount)
                put("currency", s.currency)
                put("cycle", s.cycle.wire)
                put("latest_charge_date", s.latestChargeDate)
                put("next_renewal_date", s.nextRenewalDate)
                put("category", s.category.label)
                put("note", s.note)
            })
        }
        return JSONObject().apply {
            put("version", 1)
            put("usd_to_ngn_rate", usdToNgnRate)
            put("subscriptions", arr)
        }.toString()
    }
}
