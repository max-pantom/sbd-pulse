package directory.storyboard.pulse.data

import android.content.Context
import android.content.SharedPreferences

class SubscriptionStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadSubscriptions(): List<Subscription> {
        val raw = prefs.getString(KEY_SUBS_JSON, null) ?: return emptyList()
        return runCatching { SubscriptionJsonCodec.parseImport(raw).first }.getOrDefault(emptyList())
    }

    fun saveSubscriptions(subs: List<Subscription>) {
        val encoded = SubscriptionJsonCodec.encode(subs, usdToNgnRate)
        prefs.edit().putString(KEY_SUBS_JSON, encoded).apply()
    }

    fun upsert(sub: Subscription): List<Subscription> {
        val current = loadSubscriptions().toMutableList()
        val idx = current.indexOfFirst { it.id == sub.id }
        if (idx >= 0) current[idx] = sub else current.add(sub)
        saveSubscriptions(current)
        return current
    }

    fun delete(id: String): List<Subscription> {
        val next = loadSubscriptions().filterNot { it.id == id }
        saveSubscriptions(next)
        return next
    }

    fun importJson(raw: String): Result<List<Subscription>> {
        return runCatching {
            val (parsed, rate) = SubscriptionJsonCodec.parseImport(raw)
            if (parsed.isEmpty()) error("No valid subscriptions found in JSON")
            if (rate != null && rate > 0) usdToNgnRate = rate
            saveSubscriptions(parsed)
            parsed
        }
    }

    fun clearAll() {
        prefs.edit().remove(KEY_SUBS_JSON).apply()
    }

    var usdToNgnRate: Double
        get() = prefs.getFloat(KEY_RATE, RenewalMath.DEFAULT_USD_TO_NGN.toFloat()).toDouble()
        set(value) {
            if (value > 0) prefs.edit().putFloat(KEY_RATE, value.toFloat()).apply()
        }

    var remindersEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDERS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDERS, value).apply()
        }

    var lastNotifiedDate: String
        get() = prefs.getString(KEY_LAST_NOTIFIED, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_LAST_NOTIFIED, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "pulse_subs_store"
        private const val KEY_SUBS_JSON = "subs_json"
        private const val KEY_RATE = "usd_to_ngn_rate"
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_LAST_NOTIFIED = "last_notified_date"
    }
}
