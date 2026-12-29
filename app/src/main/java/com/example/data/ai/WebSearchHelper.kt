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
 *
 * Fixes:
 * - Matches DuckDuckGo Lite `<a ... class='result-link' ...>` regardless of attribute order
 *   (`href` comes before `class` in DDG Lite HTML).
 * - Strips conversational filler words ("ابحث عن", "اعطيني معلومات عن", "search for", etc.)
 *   before querying so results strictly match the user's actual topic.
 * - Filters Wikipedia fallback results by topic relevance (no bogus unrelated articles).
 */
object WebSearchHelper {

    private val ddgAnchorRegex = Regex(
        """<a\b([^>]*\bclass=['"]result-link['"][^>]*)>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val hrefAttrRegex = Regex(
        """\bhref=['"]([^'"]+)['"]""",
        RegexOption.IGNORE_CASE
    )
    private val ddgSnippetRegex = Regex(
        """<td\b[^>]*\bclass=['"]result-snippet['"][^>]*>(.*?)</td>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("<[^>]+>")

    private val arFillerPrefixes = listOf(
        Regex("^(?:من فضلك|لو سمحت|ممكن)?\\s*(?:ابحث لي عن|ابحث عن|ابحث في|دور لي على|دور على|اعطيني معلومات عن|اعطني معلومات عن|عطني معلومات عن|معلومات عن|اخبرني عن|أخبرني عن|قولي عن|قل لي عن|حدثني عن|تصفح عن|تصفح|اعطيني روابط عن|اعطني روابط عن|روابط عن|اعطيني مواقع عن|اعطني مواقع عن|اعطيني|اعطني|عطني|هات لي|هات|جيب لي|جيبلي|جيب|أريد معلومات عن|اريد معلومات عن|ابي معلومات عن|أبي معلومات عن|أريد|اريد|ابي|أبي|بغيت|وش هو|وش هي|ايش هو|ايش هي|شو هو|شو هي|ما هو|ما هي|من هو|من هي)\\s+", RegexOption.IGNORE_CASE)
    )
    private val enFillerPrefixes = listOf(
        Regex("^(?:please\\s+)?(?:search for|search about|search the web for|look up|find me|find info about|find information about|tell me about|information about|info about|give me links for|give me websites for|websites about|sites about|links for|browse for|browse|give me|what is|what are|who is|who are)\\s+", RegexOption.IGNORE_CASE)
    )

    fun cleanSearchQuery(rawQuery: String): String {
        var q = rawQuery.trim()
        // Strip leading conversational command phrases up to 2 times (e.g. "ممكن ابحث عن قطط")
        repeat(2) {
            var changed = false
            for (re in arFillerPrefixes) {
                val next = re.replaceFirst(q, "").trim()
                if (next.isNotBlank() && next != q) {
                    q = next
                    changed = true
                }
            }
            for (re in enFillerPrefixes) {
                val next = re.replaceFirst(q, "").trim()
                if (next.isNotBlank() && next != q) {
                    q = next
                    changed = true
                }
            }
            if (!changed) return@repeat
        }
        return q.trim().trim('؟', '?', '.', '!', '،', ',').ifBlank { rawQuery.trim() }
    }

    suspend fun search(
        httpClient: OkHttpClient,
        rawQuery: String,
        isArabic: Boolean,
        maxResults: Int = 6
    ): List<WebSearchResult> = withContext(Dispatchers.IO) {
        val cleanedQuery = cleanSearchQuery(rawQuery).take(160)
        if (cleanedQuery.isBlank()) return@withContext emptyList()

        val results = mutableListOf<WebSearchResult>()
        val encoded = runCatching { URLEncoder.encode(cleanedQuery, "UTF-8") }.getOrDefault("")
        if (encoded.isBlank()) return@withContext emptyList()

        // 1. DuckDuckGo Lite (real live web links across any topic — Arabic & English)
        runCatching {
            val url = "https://lite.duckduckgo.com/lite/?q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) AstroAI/3.3")
                .header("Accept-Language", if (isArabic) "ar,en;q=0.8" else "en,ar;q=0.7")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val html = resp.body?.string().orEmpty()
                val anchors = ddgAnchorRegex.findAll(html).toList()
                val snippets = ddgSnippetRegex.findAll(html).map { cleanHtml(it.groupValues[1]) }.toList()
                anchors.forEachIndexed { idx, match ->
                    val attrs = match.groupValues[1]
                    val rawHref = hrefAttrRegex.find(attrs)?.groupValues?.get(1).orEmpty()
                    val resolvedUrl = resolveDdgUrl(rawHref)
                    val title = cleanHtml(match.groupValues[2]).take(130)
                    val snippet = snippets.getOrNull(idx).orEmpty().take(240)
                    if (isSafeUrl(resolvedUrl) && title.isNotBlank() &&
                        results.none { it.url.equals(resolvedUrl, ignoreCase = true) }
                    ) {
                        results.add(WebSearchResult(title, resolvedUrl, snippet))
                    }
                }
            }
        }

        // 2. Supplement with Wikipedia public API ONLY if DuckDuckGo returned fewer than 3 links,
        // using the cleaned topic query + strict relevance filtering so unrelated pages never leak in!
        if (results.size < 3) {
            val lang = if (cleanedQuery.any { it in '\u0600'..'\u06FF' } || isArabic) "ar" else "en"
            val coreTokens = cleanedQuery.lowercase()
                .split(Regex("[\\s,،.;:!؟?]+"))
                .filter { it.length >= 2 }

            runCatching {
                val wikiUrl = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit=6&srsearch=$encoded"
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "AstroAI/3.3 (Android)")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val arr = JSONObject(resp.body?.string().orEmpty())
                        .optJSONObject("query")
                        ?.optJSONArray("search") ?: return@use
                    val wikiCandidates = mutableListOf<Pair<Int, WebSearchResult>>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title", "").trim()
                        val snippet = cleanHtml(obj.optString("snippet", "")).take(220)
                        if (title.isBlank()) continue
                        val titleLower = title.lowercase()
                        val snippetLower = snippet.lowercase()
                        val titleHits = coreTokens.count { tok -> titleLower.contains(tok) || (tok.length >= 3 && titleLower.contains(tok.trimEnd('s', 'ة', 'ت'))) }
                        val snippetHits = coreTokens.count { tok -> snippetLower.contains(tok) }
                        if (coreTokens.isNotEmpty() && titleHits == 0 && snippetHits == 0) continue
                        val pageUrl = "https://$lang.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                        if (isSafeUrl(pageUrl) && results.none { it.url.equals(pageUrl, ignoreCase = true) }) {
                            val score = titleHits * 3 + snippetHits
                            wikiCandidates.add(score to WebSearchResult(title, pageUrl, snippet))
                        }
                    }
                    wikiCandidates.sortedByDescending { it.first }.forEach { (_, item) ->
                        if (results.none { it.url.equals(item.url, ignoreCase = true) }) {
                            results.add(item)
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
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isSafeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return (lower.startsWith("https://") || lower.startsWith("http://")) &&
            !lower.contains("duckduckgo.com/y.js") &&
            !lower.contains("ad_domain=")
    }
}
