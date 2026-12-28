package com.personal.notes.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class LinkPreviewMetadata(
    val url: String,
    val title: String?,
    val imageUrl: String?,
)

/**
 * Lightweight, timeout-bounded OpenGraph / HTML `<title>` preview fetcher with in-memory cache.
 * Never throws or blocks offline use — returns null when unreachable so UI falls back to plain link.
 */
object LinkPreviewFetcher {
    private val cache = ConcurrentHashMap<String, LinkPreviewMetadata?>()
    private val ogTitleRegex = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogTitleRevRegex = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:title["']""", RegexOption.IGNORE_CASE)
    private val ogImageRegex = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogImageRevRegex = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE)
    private val htmlTitleRegex = Regex("""<title[^>]*>([^<]{1,200})</title>""", RegexOption.IGNORE_CASE)

    fun getCached(url: String): LinkPreviewMetadata? = cache[url]

    suspend fun fetchPreview(url: String): LinkPreviewMetadata? = withContext(Dispatchers.IO) {
        if (cache.containsKey(url)) return@withContext cache[url]
        val parsed = runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 3_500
                readTimeout = 3_500
                setRequestProperty("User-Agent", "FolioNotes/1.0")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val ctype = conn.contentType.orEmpty().lowercase()
                if (ctype.isNotEmpty() && !ctype.contains("text/html") && !ctype.contains("xhtml")) {
                    return@runCatching null
                }
                val buf = CharArray(32_768)
                val read = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.read(buf) }
                if (read <= 0) return@runCatching null
                parseHtmlMetadata(url, String(buf, 0, read))
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
        if (parsed != null) {
            cache[url] = parsed
        }
        parsed
    }

    fun parseHtmlMetadata(url: String, html: String): LinkPreviewMetadata? {
        val rawTitle = ogTitleRegex.find(html)?.groupValues?.get(1)
            ?: ogTitleRevRegex.find(html)?.groupValues?.get(1)
            ?: htmlTitleRegex.find(html)?.groupValues?.get(1)
        val rawImage = ogImageRegex.find(html)?.groupValues?.get(1)
            ?: ogImageRevRegex.find(html)?.groupValues?.get(1)

        val cleanTitle = rawTitle?.let(::decodeBasicEntities)?.trim()?.takeIf { it.isNotEmpty() }
        val cleanImage = rawImage?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        if (cleanTitle == null && cleanImage == null) return null
        return LinkPreviewMetadata(url = url, title = cleanTitle, imageUrl = cleanImage)
    }

    private fun decodeBasicEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("""\s+"""), " ")
}
