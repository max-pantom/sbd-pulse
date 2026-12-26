package directory.storyboard.pulse.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

sealed class PulseResult {
    data class Success(val payload: PulsePayload, val syncedAtMs: Long) : PulseResult()
    data object NotConfigured : PulseResult()
    data object Unauthorized : PulseResult()
    data class NetworkError(val message: String) : PulseResult()
}

class PulseRepository(context: Context) {
    val prefs = SecurePrefs(context)

    fun normalizeUrl(rawUrl: String, days: Int = 35): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return when {
            withScheme.contains("?") -> withScheme
            withScheme.endsWith("/pulse") -> "$withScheme?days=$days"
            else -> "$withScheme/pulse?days=$days"
        }
    }

    suspend fun fetchLive(
        overrideUrl: String? = null,
        overrideToken: String? = null,
        days: Int = 35
    ): PulseResult = withContext(Dispatchers.IO) {
        val urlStr = overrideUrl?.trim().takeUnless { it.isNullOrBlank() } ?: prefs.endpointUrl
        val token = overrideToken?.trim().takeUnless { it.isNullOrBlank() } ?: prefs.pulseToken

        if (urlStr.isBlank() || token.isBlank()) {
            return@withContext PulseResult.NotConfigured
        }

        var conn: HttpURLConnection? = null
        try {
            val target = URL(normalizeUrl(urlStr, days))
            conn = (target.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }

            val code = conn.responseCode
            if (code == 401 || code == 403) {
                prefs.saveLastError(SecurePrefs.ERR_UNAUTHORIZED)
                return@withContext PulseResult.Unauthorized
            }
            if (code !in 200..299) {
                prefs.saveLastError(SecurePrefs.ERR_OFFLINE)
                return@withContext PulseResult.NetworkError("HTTP $code")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val payload = PulseJsonParser.parse(body)
            val nowMs = System.currentTimeMillis()
            prefs.saveCachedPayload(body, nowMs)
            PulseResult.Success(payload, nowMs)
        } catch (e: Exception) {
            prefs.saveLastError(SecurePrefs.ERR_OFFLINE)
            PulseResult.NetworkError(e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }
}
