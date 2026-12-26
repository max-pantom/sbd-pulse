package directory.storyboard.pulse.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecurePrefs(context: Context) {
    private val appContext = context.applicationContext

    private val securePrefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            appContext.getSharedPreferences(SECURE_PREFS_NAME + "_fallback", Context.MODE_PRIVATE)
        }
    }

    private val cachePrefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var endpointUrl: String
        get() = securePrefs.getString(KEY_ENDPOINT_URL, "")?.trim().orEmpty()
        set(value) {
            securePrefs.edit().putString(KEY_ENDPOINT_URL, value.trim()).apply()
        }

    var pulseToken: String
        get() = securePrefs.getString(KEY_PULSE_TOKEN, "")?.trim().orEmpty()
        set(value) {
            securePrefs.edit().putString(KEY_PULSE_TOKEN, value.trim()).apply()
        }

    val isConfigured: Boolean
        get() = endpointUrl.isNotBlank() && pulseToken.isNotBlank()

    fun saveCredentials(url: String, token: String) {
        securePrefs.edit()
            .putString(KEY_ENDPOINT_URL, url.trim())
            .putString(KEY_PULSE_TOKEN, token.trim())
            .apply()
    }

    fun clearCredentials() {
        securePrefs.edit().clear().apply()
        cachePrefs.edit().clear().apply()
    }

    fun saveCachedPayload(rawJson: String, syncedAtMs: Long = System.currentTimeMillis()) {
        cachePrefs.edit()
            .putString(KEY_CACHED_JSON, rawJson)
            .putLong(KEY_LAST_SYNC_MS, syncedAtMs)
            .remove(KEY_LAST_ERROR)
            .apply()
    }

    fun saveLastError(code: String) {
        cachePrefs.edit().putString(KEY_LAST_ERROR, code).apply()
    }

    fun getCachedPayload(): PulsePayload? {
        val raw = cachePrefs.getString(KEY_CACHED_JSON, null) ?: return null
        return try {
            PulseJsonParser.parse(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun getLastSyncMs(): Long = cachePrefs.getLong(KEY_LAST_SYNC_MS, 0L)

    fun getLastError(): String? = cachePrefs.getString(KEY_LAST_ERROR, null)

    companion object {
        private const val SECURE_PREFS_NAME = "pulse_secure_prefs"
        private const val CACHE_PREFS_NAME = "pulse_cache_prefs"
        private const val KEY_ENDPOINT_URL = "endpoint_url"
        private const val KEY_PULSE_TOKEN = "pulse_token"
        private const val KEY_CACHED_JSON = "cached_json"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_ERROR = "last_error"

        const val ERR_UNAUTHORIZED = "UNAUTHORIZED"
        const val ERR_OFFLINE = "OFFLINE"
    }
}
