package com.example.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

data class WebSearchResult(
    val title: String,
    val url: String,
    val snippet: String
)

/**
 * Lightweight, zero-API-key live web search helper for Browsing Mode.
 * Queries DuckDuckGo Lite HTML and Wikipedia public read-only search API
 * to supply real, verified URLs and fresh snippets to any active AI provider.
 */
object WebSearchHelper {

    private val ddgResultRegex = Regex(
        """<a[^>]+class=['"]result-link['"][^>]+href=['"]([^'"]+)['"][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ddgSnippetRegex = Regex(
        """<td[^>]+class=['"]result-snippet['"][^>]*>(.*?)</td>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("<[^>]+>")

    suspend fun search(
        httpClient: OkHttpClient,
        rawQuery: String,
        isArabic: Boolean,
        maxResults: Int = 6
    ): List<WebSearchResult> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim().take(160)
        if (query.isBlank()) return@withContext emptyList()

        val results = mutableListOf<WebSearchResult>()
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault("")
        if (encoded.isBlank()) return@withContext emptyList()

        // 1. DuckDuckGo Lite (real live web links across any topic)
        runCatching {
            val url = "https://lite.duckduckgo.com/lite/?q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) AstroAI/2.9")
                .header("Accept-Language", if (isArabic) "ar,en;q=0.8" else "en,ar;q=0.7")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val html = resp.body?.string().orEmpty()
                val links = ddgResultRegex.findAll(html).toList()
                val snippets = ddgSnippetRegex.findAll(html).map { cleanHtml(it.groupValues[1]) }.toList()
                links.forEachIndexed { idx, m ->
                    val resolvedUrl = resolveDdgUrl(m.groupValues[1])
                    val title = cleanHtml(m.groupValues[2]).take(120)
                    val snippet = snippets.getOrNull(idx).orEmpty().take(220)
                    if (isSafeUrl(resolvedUrl) && title.isNotBlank() &&
                        results.none { it.url.equals(resolvedUrl, ignoreCase = true) }
                    ) {
                        results.add(WebSearchResult(title, resolvedUrl, snippet))
                    }
                }
            }
        }

        // 2. Supplement with Wikipedia public search API if fewer than 3 live results
        if (results.size < 3) {
            val lang = if (rawQuery.any { it in '\u0600'..'\u06FF' } || isArabic) "ar" else "en"
            runCatching {
                val wikiUrl = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit=4&srsearch=$encoded"
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "AstroAI/2.9 (Android)")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val arr = JSONObject(resp.body?.string().orEmpty())
                        .optJSONObject("query")
                        ?.optJSONArray("search") ?: return@use
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title", "").trim()
                        val snippet = cleanHtml(obj.optString("snippet", "")).take(220)
                        if (title.isBlank()) continue
                        val pageUrl = "https://$lang.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                        if (isSafeUrl(pageUrl) && results.none { it.url.equals(pageUrl, ignoreCase = true) }) {
                            results.add(WebSearchResult(title, pageUrl, snippet))
                        }
                    }
                }
            }
        }

        results.take(maxResults)
    }

    private fun resolveDdgUrl(rawHref: String): String {
        val decoded = rawHref.replace("&amp;", "&").trim()
        val uddg = Regex("[?&]uddg=([^&]+)").find(decoded)?.groupValues?.get(1)
        if (!uddg.isNullOrBlank()) {
            return runCatching { URLDecoder.decode(uddg, "UTF-8") }.getOrDefault(decoded)
        }
        return if (decoded.startsWith("//")) "https:$decoded" else decoded
    }

    private fun cleanHtml(raw: String): String =
        raw.replace(htmlTagRegex, " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isSafeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return (lower.startsWith("https://") || lower.startsWith("http://")) &&
            !lower.contains("duckduckgo.com/y.js")
    }
}
