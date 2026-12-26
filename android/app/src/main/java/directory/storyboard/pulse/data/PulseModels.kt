package directory.storyboard.pulse.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class EventType {
    SIGNUP,
    CHECKOUT,
    PAID;

    companion object {
        fun fromWire(value: String): EventType = when (value.lowercase(Locale.US)) {
            "checkout" -> CHECKOUT
            "paid" -> PAID
            else -> SIGNUP
        }
    }
}

data class DayEvent(
    val type: EventType,
    val label: String,
    val time: String
)

data class DayBucket(
    val date: String,
    val signups: Int,
    val checkouts: Int,
    val paid: Int,
    val visits: Int?,
    val events: List<DayEvent>
) {
    val totalActivity: Int get() = signups + checkouts + paid
}

data class VariantStats(
    val views: Int,
    val checkouts: Int,
    val paid: Int
)

data class AbStats(
    val gap: VariantStats,
    val stage: VariantStats
)

data class PulseTotals(
    val users: Int,
    val free: Int,
    val pro: Int,
    val studio: Int,
    val payingExternal: Int,
    val revenueUsdNet: Double?
)

data class PulseToday(
    val visits24h: Int?,
    val signups: Int,
    val checkouts: Int,
    val paid: Int,
    val mobilePct: Int?
)

data class PulsePayload(
    val generatedAt: String,
    val totals: PulseTotals,
    val today: PulseToday,
    val ab: AbStats,
    val days: List<DayBucket>
) {
    fun dayByDate(isoDate: String): DayBucket? = days.firstOrNull { it.date == isoDate }
}

object PulseJsonParser {
    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key)

    private fun parseVariant(obj: JSONObject?): VariantStats = VariantStats(
        views = obj?.optInt("views", 0) ?: 0,
        checkouts = obj?.optInt("checkouts", 0) ?: 0,
        paid = obj?.optInt("paid", 0) ?: 0
    )

    fun parse(raw: String): PulsePayload {
        val root = JSONObject(raw)
        val totalsObj = root.optJSONObject("totals") ?: JSONObject()
        val todayObj = root.optJSONObject("today") ?: JSONObject()
        val abObj = root.optJSONObject("ab") ?: JSONObject()
        val daysArr = root.optJSONArray("days") ?: JSONArray()

        val days = buildList {
            for (i in 0 until daysArr.length()) {
                val d = daysArr.optJSONObject(i) ?: continue
                val eventsArr = d.optJSONArray("events") ?: JSONArray()
                val events = buildList {
                    for (j in 0 until eventsArr.length()) {
                        val e = eventsArr.optJSONObject(j) ?: continue
                        add(
                            DayEvent(
                                type = EventType.fromWire(e.optString("type", "signup")),
                                label = e.optString("label", "Member"),
                                time = e.optString("time", "")
                            )
                        )
                    }
                }
                add(
                    DayBucket(
                        date = d.optString("date", ""),
                        signups = d.optInt("signups", 0),
                        checkouts = d.optInt("checkouts", 0),
                        paid = d.optInt("paid", 0),
                        visits = d.optNullableInt("visits"),
                        events = events
                    )
                )
            }
        }

        return PulsePayload(
            generatedAt = root.optString("generated_at", ""),
            totals = PulseTotals(
                users = totalsObj.optInt("users", 0),
                free = totalsObj.optInt("free", 0),
                pro = totalsObj.optInt("pro", 0),
                studio = totalsObj.optInt("studio", 0),
                payingExternal = totalsObj.optInt("paying_external", 0),
                revenueUsdNet = totalsObj.optNullableDouble("revenue_usd_net")
            ),
            today = PulseToday(
                visits24h = todayObj.optNullableInt("visits_24h"),
                signups = todayObj.optInt("signups", 0),
                checkouts = todayObj.optInt("checkouts", 0),
                paid = todayObj.optInt("paid", 0),
                mobilePct = todayObj.optNullableInt("mobile_pct")
            ),
            ab = AbStats(
                gap = parseVariant(abObj.optJSONObject("gap")),
                stage = parseVariant(abObj.optJSONObject("stage"))
            ),
            days = days
        )
    }
}

object PulseFormatters {
    val LAGOS_OFFSET: ZoneOffset = ZoneOffset.ofHours(1)
    private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun todayLagos(): LocalDate = Instant.now().atOffset(LAGOS_OFFSET).toLocalDate()

    fun formatCompact(value: Int?): String {
        if (value == null) return "—"
        return when {
            value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000.0)
            else -> value.toString()
        }
    }

    fun formatCurrency(usd: Double?): String {
        if (usd == null) return "—"
        return if (usd == usd.toLong().toDouble()) {
            "$" + usd.toLong()
        } else {
            String.format(Locale.US, "$%.2f", usd)
        }
    }

    fun formatLagosTime(isoTime: String): String {
        return try {
            val instant = Instant.parse(isoTime)
            instant.atOffset(LAGOS_OFFSET).format(TIME_FMT) + " WAT"
        } catch (_: Exception) {
            ""
        }
    }

    fun initials(label: String): String {
        val parts = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "?"
        val first = parts[0].firstOrNull()?.uppercaseChar() ?: '?'
        val second = if (parts.size > 1) {
            parts[1].firstOrNull()?.uppercaseChar()
        } else {
            parts[0].drop(1).firstOrNull()?.uppercaseChar()
        }
        return if (second != null && second.isLetterOrDigit()) "$first$second" else "$first"
    }
}
