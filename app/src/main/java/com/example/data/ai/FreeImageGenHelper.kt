package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.ai.local.LocalTranslator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Zero-API-key real AI image generator fallback for standalone APK / Smart Hybrid mode.
 *
 * 1. Cleans command filler ("ارسم لي", "سوي صورة", "generate an image of", ...).
 * 2. Translates Arabic prompts to English via MyMemory public translation API (falling back
 *    to the local dictionary) so the diffusion model understands every requested detail accurately.
 * 3. Fetches a real generated JPEG image from Pollinations.ai (`?nologo=true`), validates the
 *    returned MIME type and Bitmap bytes, and handles cooldowns honestly with clear retry timing.
 */
object FreeImageGenHelper {

    private val commandPrefixesAr = listOf(
        Regex("^(?:من فضلك|لو سمحت|ممكن|تقدر|ابغاك|أبغاك)?\\s*(?:ارسم لي|ارسملي|ارسم|انشئ لي صورة|أنشئ لي صورة|انشئ صورة|أنشئ صورة|إنشاء صورة|انشاء صورة|سوي لي صورة|سويلي صورة|سوي صورة|صمم لي صورة|صمم صورة|ولد لي صورة|ولد صورة|اعطيني صورة|اعطني صورة|عطني صورة|ابي صورة|أبي صورة|ابغى صورة|أبغى صورة|وريني صورة|صورة لـ|صورة ل|صورة عن|صورة)\\s*[:\\-]?", RegexOption.IGNORE_CASE)
    )
    private val commandPrefixesEn = listOf(
        Regex("^(?:please\\s+)?(?:can you\\s+)?(?:generate|create|make|draw|paint|design|render|show)\\s+(?:me\\s+)?(?:an?\\s+)?(?:image|picture|photo|illustration|drawing)\\s+(?:of|showing|with)?\\s*[:\\-]?", RegexOption.IGNORE_CASE),
        Regex("^(?:please\\s+)?(?:draw|paint)\\s+(?:me\\s+)?", RegexOption.IGNORE_CASE)
    )

    suspend fun generate(
        baseClient: OkHttpClient,
        rawPrompt: String,
        isArabic: Boolean
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val cleaned = cleanImagePrompt(rawPrompt)
        if (cleaned.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isArabic) "اكتب وصفاً واضحاً للصورة التي تريد إنشاءها."
                    else "Please enter a clear description of the image you want to create."
                )
            )
        }

        val client = baseClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        val englishPrompt = translateToEnglishIfArabic(client, cleaned)
        val encoded = try {
            URLEncoder.encode(englishPrompt.take(300), "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            return@withContext Result.failure(
                IllegalArgumentException(if (isArabic) "تعذر ترميز وصف الصورة." else "Could not encode image prompt.")
            )
        }

        val url = "https://image.pollinations.ai/prompt/$encoded?nologo=true"

        for (attempt in 0..1) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Android) AstroAI/3.3")
                    .header("Accept", "image/*")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    val code = resp.code
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()

                    if (resp.isSuccessful && contentType.startsWith("image/")) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.size > 1024) {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                return@withContext Result.success(bmp)
                            }
                        }
                        return@withContext Result.failure(
                            Exception(
                                if (isArabic) "استُلمت بيانات صورة غير صالحة من الخادم. حاول مرة أخرى."
                                else "Received invalid image data from the server. Please try again."
                            )
                        )
                    }

                    if (code == 402 || code == 429 || code == 503) {
                        val retryAfterSec = resp.header("Retry-After")?.trim()?.toIntOrNull()
                        if (attempt == 0 && retryAfterSec != null && retryAfterSec in 1..10) {
                            delay((retryAfterSec + 1) * 1000L)
                            return@use
                        }
                        val waitNote = if (retryAfterSec != null && retryAfterSec > 0) {
                            if (isArabic) " ($retryAfterSec ثانية)" else " (${retryAfterSec}s)"
                        } else ""
                        return@withContext Result.failure(
                            Exception(
                                if (isArabic) "خادم إنشاء الصور المجاني عليه ضغط مؤقت الآن. انتظر قليلاً$waitNote ثم أعد المحاولة، أو أضف مفتاح Gemini/OpenAI من الإعدادات."
                                else "The free image generation server is briefly busy. Please wait$waitNote and retry, or add a Gemini/OpenAI key in Settings."
                            )
                        )
                    }

                    return@withContext Result.failure(
                        Exception(
                            if (isArabic) "تعذر إنشاء الصورة حالياً (HTTP $code). تحقق من الإنترنت وأعد المحاولة."
                            else "Failed to generate image (HTTP $code). Check your connection and retry."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == 1) {
                    val lower = e.message.orEmpty().lowercase()
                    val msg = if ("resolve host" in lower || "connect" in lower || "network" in lower) {
                        if (isArabic) "لا يوجد اتصال بالإنترنت لإنشاء الصورة. تحقق من الشبكة وأعد المحاولة."
                        else "No internet connection to generate image. Check your network and retry."
                    } else {
                        if (isArabic) "تعذر إنشاء الصورة: ${e.message ?: "خطأ في الاتصال"}"
                        else "Image generation failed: ${e.message ?: "Connection error"}"
                    }
                    return@withContext Result.failure(Exception(msg, e))
                }
            }
        }

        Result.failure(
            Exception(
                if (isArabic) "تعذر إنشاء الصورة حالياً. حاول مرة أخرى بعد لحظات."
                else "Could not generate the image right now. Please retry shortly."
            )
        )
    }

    fun cleanImagePrompt(rawPrompt: String): String {
        var text = rawPrompt.trim()
        for (re in commandPrefixesAr) {
            val replaced = re.replaceFirst(text, "").trim()
            if (replaced.isNotBlank() && replaced != text) {
                text = replaced
                break
            }
        }
        for (re in commandPrefixesEn) {
            val replaced = re.replaceFirst(text, "").trim()
            if (replaced.isNotBlank() && replaced != text) {
                text = replaced
                break
            }
        }
        return text.trim().trim('"', '\'', '“', '”', ':', '،', '.')
    }

    private fun translateToEnglishIfArabic(client: OkHttpClient, prompt: String): String {
        val hasArabic = prompt.any { it in '\u0600'..'\u06FF' }
        if (!hasArabic) return prompt

        // 1. Live zero-key translation via MyMemory API (accurate phrase understanding)
        runCatching {
            val encoded = URLEncoder.encode(prompt.take(240), "UTF-8")
            val req = Request.Builder()
                .url("https://api.mymemory.translated.net/get?q=$encoded&langpair=ar|en")
                .header("User-Agent", "AstroAI/3.3 (Android)")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val translated = json.optJSONObject("responseData")
                        ?.optString("translatedText", "")
                        .orEmpty()
                        .trim()
                    if (translated.isNotBlank() &&
                        !translated.contains("MYMEMORY WARNING", ignoreCase = true) &&
                        !translated.contains("QUERY LENGTH", ignoreCase = true)
                    ) {
                        return translated.trimEnd('.')
                    }
                }
            }
        }

        // 2. Offline fallback dictionary translation if MyMemory is unreachable
        return runCatching {
            LocalTranslator.tryTranslate("ترجم إلى الإنجليزية: $prompt", true)
                ?.lineSequence()
                ?.firstOrNull { it.contains("**") }
                ?.substringAfter("**")
                ?.substringBefore("**")
                ?.takeIf { it.isNotBlank() && it.none { ch -> ch in '\u0600'..'\u06FF' } }
                ?: prompt
        }.getOrDefault(prompt)
    }
}
