package directory.storyboard.pulse.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object LogoCache {
    private val memory = LruCache<String, Bitmap>(64)

    private fun cleanDomain(raw: String): String {
        return raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .lowercase()
    }

    private fun diskFile(context: Context, domain: String): File {
        val dir = File(context.cacheDir, "logos")
        if (!dir.exists()) dir.mkdirs()
        val safe = domain.replace(Regex("[^a-z0-9._-]"), "_")
        return File(dir, "$safe.png")
    }

    fun getCachedSync(context: Context, rawDomain: String): Bitmap? {
        val domain = cleanDomain(rawDomain)
        if (domain.isBlank()) return null
        memory.get(domain)?.let { return it }
        val file = diskFile(context, domain)
        if (file.exists() && file.length() > 0) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            if (bmp != null) {
                memory.put(domain, bmp)
                return bmp
            }
        }
        return null
    }

    suspend fun load(context: Context, rawDomain: String): Bitmap? = withContext(Dispatchers.IO) {
        val domain = cleanDomain(rawDomain)
        if (domain.isBlank()) return@withContext null
        getCachedSync(context, domain)?.let { return@withContext it }

        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(domain, "UTF-8")
            val url = URL("https://www.google.com/s2/favicons?domain=$encoded&sz=128")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val bytes = conn.inputStream.use { it.readBytes() }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            diskFile(context, domain).writeBytes(bytes)
            memory.put(domain, bmp)
            bmp
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
