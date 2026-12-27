package com.example.data.ai.local

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Forgiving Arabic, English, and Arabizi (Franco-Arabic) text normalizer,
 * tokenizer, stemmer, and fuzzy similarity engine for offline AI matching.
 */
object LocalTextNormalizer {

    private val AR_PREFIXES = listOf("وال", "بال", "كال", "فال", "ولل", "ال", "لل", "و", "ف", "ب", "ك", "ل")

    /**
     * Converts Arabic/Persian digits to Western ASCII digits.
     */
    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            when (c) {
                '٠', '۰' -> sb.append('0')
                '١', '۱' -> sb.append('1')
                '٢', '۲' -> sb.append('2')
                '٣', '۳' -> sb.append('3')
                '٤', '۴' -> sb.append('4')
                '٥', '۵' -> sb.append('5')
                '٦', '۶' -> sb.append('6')
                '٧', '۷' -> sb.append('7')
                '٨', '۸' -> sb.append('8')
                '٩', '۹' -> sb.append('9')
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    /**
     * Normalizes Arabic diacritics, tatweel, letter variants (Alef/Ya/Ta-Marbuta/Hamza),
     * collapses stretched characters ("هااااي" -> "هاي", "helloooo" -> "helo"),
     * and strips punctuation into single spaces.
     */
    fun normalize(raw: String, collapseRepeats: Boolean = true): String {
        val digitsNormalized = normalizeDigits(raw.lowercase(Locale.ROOT))
        val sb = StringBuilder(digitsNormalized.length)
        var lastChar = '\u0000'
        var repeatCount = 0

        for (c in digitsNormalized) {
            if (c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640') continue
            val mapped = when (c) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                'گ' -> 'ك'
                'پ' -> 'ب'
                'چ' -> 'ج'
                'ڤ' -> 'ف'
                in 'a'..'z', in '0'..'9', in '\u0621'..'\u064A' -> c
                else -> ' '
            }
            if (mapped == ' ') {
                if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
                lastChar = ' '
                repeatCount = 0
            } else if (mapped == lastChar) {
                repeatCount++
                val maxAllowed = if (collapseRepeats) 0 else 1
                if (repeatCount <= maxAllowed) {
                    sb.append(mapped)
                }
            } else {
                sb.append(mapped)
                lastChar = mapped
                repeatCount = 0
            }
        }
        return sb.toString().trim()
    }

    fun tokenize(normalized: String): List<String> =
        normalized.split(' ').filter { it.isNotBlank() }

    /**
     * Produces light Arabic stems (strips common prefixes like "ال", "وال", "بال", "لل")
     * while preserving short roots so words remain recognizable.
     */
    fun stemArabic(token: String): String {
        if (token.isEmpty() || token.first() !in '\u0621'..'\u064A') return token
        for (prefix in AR_PREFIXES) {
            if (token.startsWith(prefix) && token.length - prefix.length >= 3) {
                return token.removePrefix(prefix)
            }
        }
        return token
    }

    fun stemSet(tokens: List<String>): Set<String> {
        val out = mutableSetOf<String>()
        for (t in tokens) {
            out.add(t)
            out.add(stemArabic(t))
        }
        return out
    }

    fun hasAny(
        norm: String,
        tokens: Set<String> = tokenize(norm).toSet(),
        words: Set<String> = emptySet(),
        phrases: List<String> = emptyList()
    ): Boolean {
        if (phrases.any { p ->
                val np = normalize(p)
                np.isNotEmpty() && (norm == np || " $norm ".contains(" $np ") || norm.contains(np))
            }
        ) return true
        return words.any { w ->
            val nw = normalize(w)
            nw in tokens || stemArabic(nw) in tokens
        }
    }

    /**
     * Computes Levenshtein edit distance (bounded for fast on-device execution).
     */
    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        if (kotlin.math.abs(a.length - b.length) > 3) return max(a.length, b.length)

        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            for (j in 0..b.length) prev[j] = curr[j]
        }
        return prev[b.length]
    }

    fun isFuzzyMatch(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length < 4 || b.length < 4) return false
        val dist = editDistance(a, b)
        val maxLen = max(a.length, b.length)
        return dist == 1 || (maxLen >= 6 && dist <= 2)
    }

    /**
     * Computes a relevance score between a normalized user input and a list of keywords/phrases.
     */
    fun scoreMatch(
        norm: String,
        tokens: List<String>,
        stems: Set<String>,
        keywords: List<String>
    ): Double {
        var score = 0.0
        for (rawKw in keywords) {
            val kw = normalize(rawKw)
            if (kw.isEmpty()) continue
            if (norm == kw) {
                score += 6.0
            } else if (kw.contains(' ')) {
                if (norm.contains(kw)) score += 4.5
                else {
                    val kwTokens = tokenize(kw)
                    val hits = kwTokens.count { kt -> kt in stems || stemArabic(kt) in stems }
                    if (kwTokens.isNotEmpty() && hits == kwTokens.size) score += 3.5
                    else if (hits >= 2) score += 1.6
                }
            } else {
                val kwStem = stemArabic(kw)
                when {
                    kw in tokens -> score += 3.0
                    kwStem in stems && kwStem.length >= 3 -> score += 2.2
                    kw.length >= 4 && tokens.any { isFuzzyMatch(it, kw) || isFuzzyMatch(stemArabic(it), kwStem) } -> score += 1.8
                    kw.length >= 5 && norm.contains(kw) -> score += 1.2
                }
            }
        }
        return score
    }

    fun detectArabic(raw: String, fallbackIsArabic: Boolean): Boolean {
        val arCount = raw.count { it in '\u0600'..'\u06FF' }
        val enCount = raw.count { it in 'a'..'z' || it in 'A'..'Z' }
        return when {
            arCount > 0 && arCount >= enCount -> true
            enCount > arCount -> false
            arCount > 0 -> true
            else -> fallbackIsArabic
        }
    }
}
