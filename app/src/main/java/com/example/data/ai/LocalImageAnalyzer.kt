package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.data.ai.local.LocalTranslator
import com.example.data.model.AttachedMedia
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AnalyzedImageItem(
    val index: Int,
    val displayName: String,
    val width: Int,
    val height: Int,
    val brightness: String,
    val dominantColors: List<String>,
    val labelsEn: List<Pair<String, Int>>,
    val labelsAr: List<Pair<String, Int>>,
    val extractedText: String,
    val translatedText: String?
)

data class LocalImageAnalysisReport(
    val items: List<AnalyzedImageItem>,
    val promptContextForLlm: String
)

/**
 * Real on-device image understanding engine using bundled Google ML Kit models
 * (zero API key, zero rate limit, works offline right inside any standalone APK):
 * - ML Kit Image Labeling: detects real objects, scenes, animals, food, UI, documents, etc.
 * - ML Kit Text Recognition: reads real Latin/English text, numbers, equations, and code.
 * - Real pixel sampling: resolution, orientation, brightness, and dominant colors.
 * - Live translation via MyMemory public API (with local dictionary fallback) for OCR & labels.
 */
object LocalImageAnalyzer {

    suspend fun analyze(
        httpClient: OkHttpClient,
        attachments: List<AttachedMedia>,
        userPrompt: String,
        isArabic: Boolean
    ): LocalImageAnalysisReport = withContext(Dispatchers.IO) {
        val images = attachments.filter { !it.isVideo }.take(5)
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.45f).build()
        )
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        val wantsTranslate = userPrompt.lowercase().let { p ->
            "ترجم" in p || "معنى" in p || "translate" in p || "meaning" in p || "بالعربي" in p || "بالانجليزي" in p || "in arabic" in p || "in english" in p
        }

        val items = mutableListOf<AnalyzedImageItem>()
        try {
            images.forEachIndexed { idx, media ->
                val bmp = media.previewBitmap
                    ?: media.bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    ?: return@forEachIndexed

                val input = InputImage.fromBitmap(bmp, 0)

                val detectedLabels = runCatching {
                    labeler.process(input).awaitResult()
                        .sortedByDescending { it.confidence }
                        .take(8)
                        .map { it.text to (it.confidence * 100).toInt() }
                }.getOrDefault(emptyList())

                val extractedText = runCatching {
                    recognizer.process(input).awaitResult().text.trim()
                }.getOrDefault("")

                val labelsAr = detectedLabels.map { (label, conf) ->
                    translateLabelToArabic(httpClient, label) to conf
                }

                val translatedText = if (extractedText.isNotBlank() && (wantsTranslate || isArabic)) {
                    translateTextLive(
                        httpClient = httpClient,
                        text = extractedText.take(450),
                        targetIsArabic = !userPrompt.lowercase().let { "بالانجليزي" in it || "in english" in it || "to english" in it }
                    )
                } else null

                val (brightness, colors) = inspectVisualStats(bmp, isArabic)

                items.add(
                    AnalyzedImageItem(
                        index = idx + 1,
                        displayName = media.displayName,
                        width = bmp.width,
                        height = bmp.height,
                        brightness = brightness,
                        dominantColors = colors,
                        labelsEn = detectedLabels,
                        labelsAr = labelsAr,
                        extractedText = extractedText,
                        translatedText = translatedText
                    )
                )
            }
        } finally {
            runCatching { labeler.close() }
            runCatching { recognizer.close() }
        }

        val llmContext = buildString {
            appendLine("REAL ON-DEVICE IMAGE ANALYSIS (extracted directly from the user's attached image(s) via Google ML Kit):")
            items.forEach { item ->
                appendLine("--- Image #${item.index} (${item.width}x${item.height}, brightness: ${item.brightness}, colors: ${item.dominantColors.joinToString(", ")}) ---")
                if (item.labelsEn.isNotEmpty()) {
                    appendLine("Detected objects/scenes: " + item.labelsEn.joinToString(", ") { "${it.first} (${it.second}%)" })
                } else {
                    appendLine("Detected objects/scenes: none above confidence threshold")
                }
                if (item.extractedText.isNotBlank()) {
                    appendLine("Exact extracted text (OCR):\n\"\"\"\n${item.extractedText.take(1200)}\n\"\"\"")
                } else {
                    appendLine("Exact extracted text (OCR): no Latin/English text detected")
                }
                if (!item.translatedText.isNullOrBlank()) {
                    appendLine("Translated text: ${item.translatedText}")
                }
            }
            appendLine("Instructions: Answer the user's exact request based strictly on these real observations. Never invent details you did not see. If the user asks to translate, focus clearly on the extracted text and translation. If they ask what is in the image, describe the detected objects, colors, and text naturally in the user's language/dialect.")
        }.trim()

        LocalImageAnalysisReport(items = items, promptContextForLlm = llmContext)
    }

    fun formatDynamicReply(
        report: LocalImageAnalysisReport,
        userPrompt: String,
        isArabic: Boolean
    ): String {
        if (report.items.isEmpty()) {
            return if (isArabic) "تعذر قراءة الصورة المرفقة. حاول إرفاق صورة بصيغة JPG أو PNG أوضح."
            else "Could not read the attached image. Please attach a clear JPG or PNG image."
        }
        val p = userPrompt.lowercase()
        val asksTranslate = "ترجم" in p || "معنى" in p || "translate" in p || "meaning" in p || "بالعربي" in p || "بالانجليزي" in p
        val asksReadOnly = "اقرأ" in p || "اقرا" in p || "مكتوب" in p || "النص" in p || "read" in p || "extract" in p || "ocr" in p

        val sb = StringBuilder()
        report.items.forEachIndexed { i, item ->
            if (report.items.size > 1) {
                sb.appendLine(if (isArabic) "### الصورة ${item.index}" else "### Image ${item.index}")
            }

            if (asksTranslate) {
                if (item.extractedText.isNotBlank()) {
                    if (isArabic) {
                        sb.appendLine("📝 **النص المكتوب في الصورة:**")
                        sb.appendLine(item.extractedText)
                        if (!item.translatedText.isNullOrBlank()) {
                            sb.appendLine()
                            sb.appendLine("🌐 **الترجمة:**")
                            sb.appendLine(item.translatedText)
                        }
                    } else {
                        sb.appendLine("📝 **Text found in image:**")
                        sb.appendLine(item.extractedText)
                        if (!item.translatedText.isNullOrBlank()) {
                            sb.appendLine()
                            sb.appendLine("🌐 **Translation:**")
                            sb.appendLine(item.translatedText)
                        }
                    }
                } else {
                    sb.appendLine(
                        if (isArabic) "لم أجد نصاً إنجليزياً واضحاً لترجمته في هذه الصورة. *(ملاحظة: قراءة النصوص العربية باليد أو بخطوط معقدة تحتاج إضافة مفتاح Gemini أو OpenAI في الإعدادات لدقة كاملة).*"
                        else "No clear Latin/English text was found to translate in this image."
                    )
                }
            } else if (asksReadOnly) {
                if (item.extractedText.isNotBlank()) {
                    sb.appendLine(if (isArabic) "📖 **ما قرأته داخل الصورة:**" else "📖 **Text extracted from image:**")
                    sb.appendLine(item.extractedText)
                    if (!item.translatedText.isNullOrBlank() && isArabic) {
                        sb.appendLine()
                        sb.appendLine("🌐 **الترجمة التقريبية:**\n${item.translatedText}")
                    }
                } else {
                    sb.appendLine(
                        if (isArabic) "لم يظهر نص إنجليزي واضح في الصورة. *(إذا كان النص بالعربية فقط، أضف مفتاح Gemini أو ChatGPT في الإعدادات لقراءته وترجمته بدقة كاملة).*"
                        else "No readable Latin text was detected in this image."
                    )
                }
            } else {
                // Full description grounded strictly on real ML Kit detections & pixels
                val labels = if (isArabic) item.labelsAr else item.labelsEn
                if (isArabic) {
                    if (labels.isNotEmpty()) {
                        sb.appendLine("👁️ **ما أراه في الصورة:**")
                        labels.take(6).forEach { (name, conf) ->
                            sb.appendLine("- **$name** ($conf%)")
                        }
                    } else {
                        sb.appendLine("👁️ فحصت الصورة (${item.width}×${item.height}) لكن العناصر بداخلها غير واضحة بما يكفي لتحديدها محلياً.")
                    }
                    sb.appendLine()
                    sb.appendLine("🎨 **الألوان والإضاءة:** ${item.brightness} · الألوان السائدة: ${item.dominantColors.joinToString("، ")}")
                    if (item.extractedText.isNotBlank()) {
                        sb.appendLine()
                        sb.appendLine("📝 **النص المكتوب فيها:**")
                        sb.appendLine(item.extractedText.take(600))
                        if (!item.translatedText.isNullOrBlank()) {
                            sb.appendLine()
                            sb.appendLine("🌐 **ترجمة النص:**")
                            sb.appendLine(item.translatedText)
                        }
                    }
                } else {
                    if (labels.isNotEmpty()) {
                        sb.appendLine("👁️ **What I see in this image:**")
                        labels.take(6).forEach { (name, conf) ->
                            sb.appendLine("- **$name** ($conf%)")
                        }
                    } else {
                        sb.appendLine("👁️ Inspected the image (${item.width}×${item.height}), though specific objects were below the on-device confidence threshold.")
                    }
                    sb.appendLine()
                    sb.appendLine("🎨 **Tone & colors:** ${item.brightness} · Dominant: ${item.dominantColors.joinToString(", ")}")
                    if (item.extractedText.isNotBlank()) {
                        sb.appendLine()
                        sb.appendLine("📝 **Extracted text:**")
                        sb.appendLine(item.extractedText.take(600))
                        if (!item.translatedText.isNullOrBlank()) {
                            sb.appendLine()
                            sb.appendLine("🌐 **Translation:**")
                            sb.appendLine(item.translatedText)
                        }
                    }
                }
            }
            if (i < report.items.lastIndex) sb.appendLine("\n---\n")
        }

        return sb.toString().trim()
    }

    private fun inspectVisualStats(bmp: Bitmap, isArabic: Boolean): Pair<String, List<String>> {
        val scaled = Bitmap.createScaledBitmap(bmp, 32, 32, true)
        var lumSum = 0.0
        val buckets = mutableMapOf<String, Int>()
        val count = scaled.width * scaled.height
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val p = scaled.getPixel(x, y)
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                lumSum += (0.299 * r + 0.587 * g + 0.114 * b)
                val cname = classifyColor(r, g, b, isArabic)
                buckets[cname] = (buckets[cname] ?: 0) + 1
            }
        }
        val avgLum = lumSum / count
        val brightness = when {
            avgLum > 180 -> if (isArabic) "ساطعة" else "Bright"
            avgLum > 95 -> if (isArabic) "متوازنة" else "Balanced"
            else -> if (isArabic) "داكنة" else "Dark"
        }
        val topColors = buckets.entries.sortedByDescending { it.value }.take(3).map { it.key }
        return brightness to topColors
    }

    private fun classifyColor(r: Int, g: Int, b: Int, ar: Boolean): String {
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val sat = if (max == 0) 0f else (max - min).toFloat() / max
        if (max < 45) return if (ar) "أسود" else "Black"
        if (min > 210) return if (ar) "أبيض" else "White"
        if (sat < 0.16f) return if (ar) "رمادي" else "Gray"
        val hsv = FloatArray(3)
        Color.RGBToHSV(r, g, b, hsv)
        return when (hsv[0]) {
            in 0f..22f, in 340f..360f -> if (ar) "أحمر" else "Red"
            in 22f..48f -> if (ar) "برتقالي/بني" else "Orange/Brown"
            in 48f..72f -> if (ar) "أصفر" else "Yellow"
            in 72f..165f -> if (ar) "أخضر" else "Green"
            in 165f..255f -> if (ar) "أزرق" else "Blue"
            in 255f..300f -> if (ar) "بنفسجي" else "Purple"
            else -> if (ar) "وردي" else "Pink"
        }
    }

    private fun translateLabelToArabic(httpClient: OkHttpClient, label: String): String {
        val known = mapOf(
            "cat" to "قطة", "dog" to "كلب", "car" to "سيارة", "vehicle" to "مركبة", "sky" to "سماء",
            "cloud" to "سحاب", "tree" to "شجرة", "plant" to "نبات", "flower" to "زهرة", "food" to "طعام",
            "building" to "مبنى", "house" to "منزل", "person" to "شخص", "smile" to "ابتسامة", "face" to "وجه",
            "hand" to "يد", "phone" to "هاتف", "mobile phone" to "هاتف محمول", "computer" to "حاسوب",
            "laptop" to "حاسوب محمول", "screen" to "شاشة", "text" to "نص", "paper" to "ورقة",
            "document" to "مستند", "book" to "كتاب", "screenshot" to "لقطة شاشة", "water" to "ماء",
            "sea" to "بحر", "beach" to "شاطئ", "mountain" to "جبل", "road" to "طريق", "street" to "شارع",
            "city" to "مدينة", "night" to "ليل", "sunset" to "غروب", "sun" to "شمس", "moon" to "قمر",
            "animal" to "حيوان", "bird" to "طائر", "horse" to "حصان", "lion" to "أسد", "fish" to "سمكة",
            "table" to "طاولة", "chair" to "كرسي", "room" to "غرفة", "bed" to "سرير", "shoe" to "حذاء",
            "clothing" to "ملابس", "jacket" to "سترة", "glasses" to "نظارة", "watch" to "ساعة",
            "pen" to "قلم", "logo" to "شعار", "cartoon" to "رسوم كرتونية", "drawing" to "رسم",
            "art" to "فن", "sport" to "رياضة", "ball" to "كرة", "soccer" to "كرة قدم", "coffee" to "قهوة",
            "cup" to "كوب", "bottle" to "زجاجة", "cake" to "كعك", "fruit" to "فاكهة", "desert" to "صحراء",
            "forest" to "غابة", "grass" to "عشب", "nature" to "طبيعة", "indoor" to "داخل مبنى",
            "outdoor" to "في الخارج", "product" to "منتج", "electronics" to "إلكترونيات", "font" to "خط نصي"
        )
        known[label.lowercase()]?.let { return it }
        return translateTextLive(httpClient, label, targetIsArabic = true) ?: label
    }

    private fun translateTextLive(
        httpClient: OkHttpClient,
        text: String,
        targetIsArabic: Boolean
    ): String? {
        val clean = text.replace('\n', ' ').trim().take(420)
        if (clean.isBlank()) return null
        val pair = if (targetIsArabic) "en|ar" else "ar|en"
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder()
                .url("https://api.mymemory.translated.net/get?q=$encoded&langpair=$pair")
                .header("User-Agent", "AstroAI/4.1 (Android)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val t = JSONObject(resp.body?.string().orEmpty())
                        .optJSONObject("responseData")
                        ?.optString("translatedText", "")
                        .orEmpty()
                        .trim()
                    if (t.isNotBlank() &&
                        !t.contains("MYMEMORY WARNING", ignoreCase = true) &&
                        !t.contains("QUERY LENGTH", ignoreCase = true)
                    ) return t
                }
            }
        }
        return runCatching {
            val cmd = if (targetIsArabic) "ترجم إلى العربية: $clean" else "ترجم إلى الإنجليزية: $clean"
            LocalTranslator.tryTranslate(cmd, targetIsArabic)
                ?.lineSequence()
                ?.firstOrNull { it.contains("**") }
                ?.substringAfter("**")
                ?.substringBefore("**")
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
