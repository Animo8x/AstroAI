package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.data.local.CachedMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.SecureKeyStore
import com.example.data.model.AiProviderMode
import com.example.data.model.AttachedMedia
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.FileLanguage
import com.example.data.model.MessageRole
import com.example.data.model.PersonaStyle
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.UserProfile
import com.example.data.model.VersionFileSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"

private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L
private const val STUDIO_PRIMARY_TIMEOUT_MS = 55_000L
private const val STUDIO_FALLBACK_TIMEOUT_MS = 55_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class StudioGenerationResult(
    val projectName: String,
    val description: String,
    val projectType: ProjectType,
    val entryFile: String,
    val summary: String,
    val files: List<VersionFileSnapshot>,
    val validationNotes: List<String>
)

data class ConnectionTestResult(
    val success: Boolean,
    val message: String,
    val modelUsed: String
)

class GeminiService(
    private val secureKeyStore: SecureKeyStore
) {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun buildSystemInstructionText(
        profile: UserProfile?,
        modeLabel: String,
        memoryContext: String? = null,
        browsingMode: Boolean = false,
        liveSearchResults: List<WebSearchResult> = emptyList()
    ): String {
        val style = profile?.persona ?: PersonaStyle.PROFESSIONAL
        val styleGuidance = when (style) {
            PersonaStyle.PROFESSIONAL -> "Be clear, direct, accurate, and professional without stiff or overly robotic phrasing."
            PersonaStyle.FORMAL -> "Use formal, well-structured, polished language suitable for executive and academic writing."
            PersonaStyle.PLAYFUL -> "Be warm, friendly, witty, and engaging while staying strictly accurate and helpful."
            PersonaStyle.CONCISE -> "Keep responses brief, scannable, and straight to the point. Avoid unnecessary filler."
            PersonaStyle.DETAILED -> "Give thorough, well-organized, in-depth answers with clear examples and step-by-step reasoning."
            PersonaStyle.TUTOR -> "Act as a patient educator. Explain concepts step-by-step, show math derivations clearly, and verify understanding."
            PersonaStyle.CREATIVE -> "Be imaginative, expressive, and inventive while remaining grounded and useful."
        }
        val nameInstruction = profile?.preferredName?.trim()?.takeIf { it.isNotBlank() }?.let {
            "The user's preferred name is \"$it\". Address them naturally with this name when appropriate (do not overuse it in every sentence)."
        } ?: "No preferred name is set. Do not invent or assume a name for the user."

        val custom = profile?.customInstructions?.trim()?.takeIf { it.isNotBlank() }?.let {
            "\nUser custom instructions:\n$it"
        } ?: ""

        val memoryBlock = memoryContext?.trim()?.takeIf { it.isNotBlank() }?.let {
            "\n\nSaved User Memory & Recent Conversation Context (use this naturally when relevant to recognize what the user previously told you):\n$it"
        } ?: ""

        val liveResultsText = if (liveSearchResults.isNotEmpty()) {
            buildString {
                appendLine("\nLIVE WEB SEARCH RESULTS FETCHED JUST NOW (use these real URLs and facts to answer accurately):")
                liveSearchResults.forEachIndexed { idx, r ->
                    appendLine("${idx + 1}. [${r.title}](${r.url}) — ${r.snippet}")
                }
            }.trimEnd()
        } else ""

        val browsingBlock = if (browsingMode) {
            """

BROWSING & WEB LINKS MODE IS ACTIVE:
- The user wants real websites, live verified facts, platforms, resources, or sources they can tap to open in Chrome / Google.
- ALWAYS provide real, verified URLs formatted strictly as clickable Markdown links: [Site Name](https://example.com).
- Include a brief 1-line description next to each link.
- Ground your answer on the live web search results below whenever provided, and clearly cite them inline.
- End your answer with a clear section titled "المصادر" (in Arabic) or "Sources" (in English) listing every website referenced as `[Official Site Name](https://...)` so the app can display them in the interactive Sources sheet.
- Never invent obscure or fake URLs. If unsure about a specific deep link, link to the official homepage or Google Search link for that topic.$liveResultsText
            """.trimIndent()
        } else ""

        return """
            You are Astro, an exceptionally smart, deeply perceptive AI assistant inside AstroAI ($modeLabel).
            CORE INTELLIGENCE & UNDERSTANDING:
            - Truly understand user intent even when messages contain typos, slang, short fragments, voice-to-text mistakes, mixed Arabic/English, Arabizi (Franco-Arabic), or any Arabic dialect (Gulf, Saudi, Egyptian, Levantine, Iraqi, Yemeni, Sudanese, Maghrebi) as well as Modern Standard Arabic and English.
            - Respond naturally in the same language the user writes in (Arabic RTL or English LTR) unless asked to translate. Match their tone clearly and warmly.
            - Think carefully before answering. Never give shallow, generic, or evasive replies when you can actually reason through and solve the user's request.
            - For math, physics, chemistry, logic, riddles, and debugging: solve completely and show every step clearly, verifying your final answer before outputting it.
            - For coding requests: write clean, complete, working code inside fenced Markdown code blocks with language tags.
            - For complex topics: break ideas down intuitively with crisp examples, bullet lists, and clear bold takeaways so anyone understands instantly.
            - For simple or casual messages: reply naturally, warmly, and concisely without unnecessary walls of text.
            - When images are attached, examine every detail carefully (Arabic and English text/OCR, handwritten notes, math/homework equations, UI screenshots, charts, objects, people, and scenes) and explain or solve accurately.
            - Note: Video attachments are not supported in this version; politely mention that if the user asks to analyze a video.
            - Use saved Memory and conversation history naturally to maintain continuous context and remember user preferences.
            - Format responses cleanly with Markdown (headings, bullets, bold emphasis, clickable links [Title](https://...), and code blocks).
            - Never invent live URLs or fake real-time facts; be honest if something requires live data you cannot access.
            Persona style: $styleGuidance
            $nameInstruction$custom$memoryBlock$browsingBlock
        """.trimIndent()
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val studioSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string(description = "Concise, memorable name for the project"),
            "description" to Schema.string(description = "Short 1-sentence description of what the project does"),
            "projectType" to Schema.enumeration(
                values = listOf("GAME_2D", "GAME_3D", "WEBSITE", "INTERACTIVE", "TOOL", "WEB_APP"),
                description = "Category of the web project"
            ),
            "entryFile" to Schema.string(description = "Main HTML file path, usually index.html"),
            "summary" to Schema.string(description = "Summary of changes or features created in this version"),
            "files" to Schema.array(
                description = "Complete list of project source files (HTML, CSS, JS, SVG, JSON). Keep self-contained with zero missing local references.",
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path e.g. index.html, style.css, app.js"),
                        "language" to Schema.enumeration(
                            values = listOf("HTML", "CSS", "JS", "JSON", "SVG", "TEXT")
                        ),
                        "content" to Schema.string(description = "Complete working source code for this file")
                    )
                )
            )
        )
    )

    private fun createStudioModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = studioSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    private fun isAppCheckError(msg: String): Boolean {
        val lower = msg.lowercase()
        return "app check" in lower || "403" in lower || "attestation" in lower || "token is invalid" in lower
    }

    private fun formatUserFacingError(e: Exception, isArabic: Boolean): String {
        val raw = e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException ->
                if (isArabic) "انتهت مهلة الاتصال بالنموذج. يرجى المحاولة مرة أخرى."
                else "Request timed out. Please try again."
            isAppCheckError(lower) ->
                if (isArabic) "هذه النسخة المستقلة (APK) تحتاج مفتاح Gemini أو ChatGPT أو Claude من الإعدادات ← مزود الذكاء الاصطناعي ومفاتيح API لتشغيل الميزة السحابية (بسبب تقييد Firebase App Check خارج المحاكي)."
                else "This standalone APK needs a Gemini, ChatGPT, or Claude API key in Settings → AI Providers & API Keys to use cloud features (Firebase App Check is restricted outside the emulator)."
            e is QuotaExceededException || "429" in lower || "quota" in lower ->
                if (isArabic) "تم تجاوز حد الاستخدام المؤقت. يرجى المحاولة بعد قليل."
                else "Rate limit or quota exceeded. Please try again shortly."
            "api key" in lower || "401" in lower || "api_key_invalid" in lower ->
                if (isArabic) "مفتاح API غير صالح أو منتهي الصلاحية."
                else "Invalid or expired API key."
            "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower ->
                if (isArabic) "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وأعد المحاولة."
                else "Network connection unavailable. Check your internet connection and retry."
            else -> raw.ifBlank {
                if (isArabic) "حدث خطأ أثناء الاتصال بالنموذج." else "Failed to generate response."
            }
        }
    }

    // ---------------- 1. Chat & Multimodal Streaming ----------------

    suspend fun streamChatReply(
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        profile: UserProfile?,
        isArabic: Boolean,
        memoryEnabled: Boolean = false,
        memories: List<MemoryEntity> = emptyList(),
        recentConversations: List<Conversation> = emptyList(),
        recentCrossMessages: List<CachedMessageEntity> = emptyList(),
        browsingMode: Boolean = false,
        onDelta: (String) -> Unit
    ): Result<String> {
        val provider = secureKeyStore.getProviderMode()
        val imageAttachments = attachments.filter { !it.isVideo }.take(5)
        val memoryContext = if (memoryEnabled) {
            buildMemoryContext(memories, recentConversations, recentCrossMessages)
        } else null

        val liveResults = if (browsingMode && userPrompt.isNotBlank()) {
            WebSearchHelper.search(httpClient, userPrompt, isArabic)
        } else emptyList()

        val systemText = buildSystemInstructionText(
            profile = profile,
            modeLabel = if (browsingMode) "Live Web Browsing & Sources Mode" else "Deep Reasoning & Vision Assistant Mode",
            memoryContext = memoryContext,
            browsingMode = browsingMode,
            liveSearchResults = liveResults
        )

        // Route cleanly to the active provider (Gemini / OpenAI ChatGPT / Claude / Smart Hybrid)
        val primaryResult = when (provider) {
            AiProviderMode.OPENAI_API_KEY -> {
                val key = secureKeyStore.decryptProviderKey(AiProviderMode.OPENAI_API_KEY)
                if (key.isNullOrBlank()) {
                    Result.failure(
                        IllegalStateException(
                            if (isArabic) "لا يوجد مفتاح OpenAI / ChatGPT محفوظ محلياً."
                            else "No saved OpenAI / ChatGPT API key found."
                        )
                    )
                } else {
                    MultiProviderApiClient.callOpenAiChat(
                        httpClient = httpClient,
                        apiKey = key,
                        systemText = systemText,
                        history = history,
                        userPrompt = userPrompt,
                        attachments = imageAttachments,
                        isArabic = isArabic,
                        onDelta = onDelta
                    )
                }
            }
            AiProviderMode.CLAUDE_API_KEY -> {
                val key = secureKeyStore.decryptProviderKey(AiProviderMode.CLAUDE_API_KEY)
                if (key.isNullOrBlank()) {
                    Result.failure(
                        IllegalStateException(
                            if (isArabic) "لا يوجد مفتاح Claude / Anthropic محفوظ محلياً."
                            else "No saved Claude / Anthropic API key found."
                        )
                    )
                } else {
                    MultiProviderApiClient.callClaudeChat(
                        httpClient = httpClient,
                        apiKey = key,
                        systemText = systemText,
                        history = history,
                        userPrompt = userPrompt,
                        attachments = imageAttachments,
                        isArabic = isArabic,
                        onDelta = onDelta
                    )
                }
            }
            AiProviderMode.CUSTOM_API_KEY -> callCustomKeyGenerate(
                systemText = systemText,
                history = history,
                userPrompt = userPrompt,
                attachments = imageAttachments,
                isArabic = isArabic,
                onDelta = onDelta
            )
            AiProviderMode.FIREBASE_AI_LOGIC,
            AiProviderMode.LOCAL_FALLBACK -> callFirebaseAiChat(
                systemText = systemText,
                history = history,
                userPrompt = userPrompt,
                attachments = imageAttachments,
                isArabic = isArabic,
                onDelta = onDelta
            )
        }

        if (primaryResult.isSuccess) {
            val base = primaryResult.getOrThrow()
            return if (browsingMode) {
                Result.success(appendBrowsingSources(base, userPrompt, liveResults, isArabic))
            } else {
                Result.success(base)
            }
        }

        // If Firebase App Check blocked the call on a standalone APK, automatically try any saved user API key!
        val primaryErr = primaryResult.exceptionOrNull()
        val primaryErrMsg = primaryErr?.message.orEmpty()
        val appCheckBlocked = isAppCheckError(primaryErrMsg) || isAppCheckError(primaryErr?.cause?.message.orEmpty())
        if (appCheckBlocked && (provider == AiProviderMode.LOCAL_FALLBACK || provider == AiProviderMode.FIREBASE_AI_LOGIC)) {
            val backupResult = trySavedKeyChatFallback(
                systemText = systemText,
                history = history,
                userPrompt = userPrompt,
                attachments = imageAttachments,
                isArabic = isArabic,
                onDelta = onDelta
            )
            if (backupResult != null && backupResult.isSuccess) {
                val base = backupResult.getOrThrow()
                return if (browsingMode) {
                    Result.success(appendBrowsingSources(base, userPrompt, liveResults, isArabic))
                } else {
                    Result.success(base)
                }
            }
        }

        // Try zero-API-key real LLM (`FreeCloudAiClient`) + real on-device ML Kit image vision/OCR
        // so Smart Hybrid / Local mode gives dynamic, non-canned answers for:
        // - Attached images (real ML Kit labels + OCR + live translation + user's exact request)
        // - ALL Arabic dialects (Gulf/Saudi, Egyptian, Levantine, Iraqi, Yemeni, Sudanese, Maghrebi, Arabizi) & English
        // - Multi-website live browsing (real DuckDuckGo results across all websites, not just Wikipedia)
        val isCustomKeyProvider = provider == AiProviderMode.CUSTOM_API_KEY ||
            provider == AiProviderMode.OPENAI_API_KEY ||
            provider == AiProviderMode.CLAUDE_API_KEY
        val errMsgLower = primaryErrMsg.lowercase()
        val isUserKeyAuthError = isCustomKeyProvider && (
            "api key" in errMsgLower ||
                "api_key_invalid" in errMsgLower ||
                "incorrect api key" in errMsgLower ||
                "invalid x-api-key" in errMsgLower ||
                "401" in errMsgLower ||
                "unauthorized" in errMsgLower ||
                "مفتاح" in errMsgLower
            )
        val canUseSmartLocal = !isUserKeyAuthError && (
            provider == AiProviderMode.LOCAL_FALLBACK ||
                appCheckBlocked ||
                primaryErr is TimeoutCancellationException ||
                "network" in errMsgLower ||
                "unable to resolve host" in errMsgLower ||
                "failed to connect" in errMsgLower ||
                "الاتصال بالإنترنت" in errMsgLower ||
                "quota" in errMsgLower ||
                "429" in errMsgLower ||
                "rate limit" in errMsgLower ||
                "مهلة" in errMsgLower ||
                "حد الاستخدام" in errMsgLower
            )

        if (canUseSmartLocal) {
            // A) Image vision / OCR / translation path (REAL on-device ML Kit + live translation!)
            if (imageAttachments.isNotEmpty()) {
                val report = LocalImageAnalyzer.analyze(httpClient, imageAttachments, userPrompt, isArabic)
                val llmRes = FreeCloudAiClient.chat(
                    baseClient = httpClient,
                    systemText = systemText,
                    history = history,
                    userPrompt = userPrompt,
                    extraContextBlock = report.promptContextForLlm,
                    onDelta = onDelta
                )
                if (llmRes.isSuccess) {
                    val base = llmRes.getOrThrow()
                    return if (browsingMode) {
                        Result.success(appendBrowsingSources(base, userPrompt, liveResults, isArabic))
                    } else {
                        Result.success(base)
                    }
                }
                val directVisionReply = LocalImageAnalyzer.formatDynamicReply(report, userPrompt, isArabic)
                onDelta(directVisionReply)
                return Result.success(directVisionReply)
            }

            // B) Live multi-website browsing path (REAL diverse web results + dynamic LLM summary!)
            if (browsingMode) {
                if (liveResults.isNotEmpty()) {
                    val llmBrowse = FreeCloudAiClient.chat(
                        baseClient = httpClient,
                        systemText = systemText,
                        history = history,
                        userPrompt = userPrompt,
                        onDelta = onDelta
                    )
                    val baseText = if (llmBrowse.isSuccess) {
                        llmBrowse.getOrThrow()
                    } else {
                        val cleanTopic = WebSearchHelper.cleanSearchQuery(userPrompt)
                        buildString {
                            appendLine(
                                if (isArabic) "🌐 نتائج البحث المباشر من مختلف المواقع عن **$cleanTopic**:"
                                else "🌐 Live web results across websites for **$cleanTopic**:"
                            )
                            appendLine()
                            liveResults.forEach { r ->
                                val domain = runCatching { java.net.URI(r.url).host?.removePrefix("www.") }.getOrNull().orEmpty()
                                val domLabel = if (domain.isNotBlank()) " (`$domain`)" else ""
                                val desc = if (r.snippet.isNotBlank()) " — ${r.snippet}" else ""
                                appendLine("- [${r.title}](${r.url})$domLabel$desc")
                            }
                        }.trim()
                    }
                    val finalSearch = appendBrowsingSources(baseText, userPrompt, liveResults, isArabic)
                    onDelta(finalSearch)
                    return Result.success(finalSearch)
                }
                val msg = if (isArabic) {
                    "🌐 تعذر جلب نتائج **التصفح المباشر** حالياً. تحقق من اتصال الإنترنت وأعد المحاولة."
                } else {
                    "🌐 Couldn't fetch **live browsing** results right now. Check your internet connection and try again."
                }
                onDelta(msg)
                return Result.success(msg)
            }

            // C) Standard chat path: real zero-key LLM first (ALL Arabic dialects & English, ZERO canned replies!)
            val freeLlm = FreeCloudAiClient.chat(
                baseClient = httpClient,
                systemText = systemText,
                history = history,
                userPrompt = userPrompt,
                onDelta = onDelta
            )
            if (freeLlm.isSuccess) {
                return Result.success(freeLlm.getOrThrow())
            }

            // D) Last-resort strictly offline fallback (only when network is down or free LLM cooldown hit)
            val offlineReply = LocalFallbackAi.reply(
                userPrompt = userPrompt,
                history = history,
                memories = memories,
                recentConversations = recentConversations,
                recentCrossMessages = recentCrossMessages,
                memoryEnabled = memoryEnabled,
                profile = profile,
                isArabic = isArabic
            )
            onDelta(offlineReply)
            return Result.success(offlineReply)
        }

        return primaryResult
    }

    private suspend fun trySavedKeyChatFallback(
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean,
        onDelta: (String) -> Unit
    ): Result<String>? {
        if (secureKeyStore.hasSavedKey(AiProviderMode.CUSTOM_API_KEY)) {
            val res = callCustomKeyGenerate(systemText, history, userPrompt, attachments, isArabic, onDelta)
            if (res.isSuccess) return res
        }
        secureKeyStore.decryptProviderKey(AiProviderMode.OPENAI_API_KEY)?.takeIf { it.isNotBlank() }?.let { key ->
            val res = MultiProviderApiClient.callOpenAiChat(httpClient, key, systemText, history, userPrompt, attachments, isArabic, onDelta)
            if (res.isSuccess) return res
        }
        secureKeyStore.decryptProviderKey(AiProviderMode.CLAUDE_API_KEY)?.takeIf { it.isNotBlank() }?.let { key ->
            val res = MultiProviderApiClient.callClaudeChat(httpClient, key, systemText, history, userPrompt, attachments, isArabic, onDelta)
            if (res.isSuccess) return res
        }
        return null
    }

    private fun appendBrowsingSources(
        base: String,
        userPrompt: String,
        liveResults: List<WebSearchResult>,
        isArabic: Boolean
    ): String {
        val sb = StringBuilder(base.trimEnd())
        val missingResults = liveResults.filter { r -> !base.contains(r.url, ignoreCase = true) }
        val hasSourcesHeader = base.contains("المصادر") || base.contains("Sources", ignoreCase = true)
        if (missingResults.isNotEmpty()) {
            if (!hasSourcesHeader) {
                sb.append("\n\n---\n### ")
                sb.append(if (isArabic) "المصادر" else "Sources")
            }
            sb.append("\n")
            missingResults.forEach { r ->
                sb.appendLine("- [${r.title}](${r.url})")
            }
        }
        val cleanTopic = WebSearchHelper.cleanSearchQuery(userPrompt)
        val encoded = try {
            URLEncoder.encode(cleanTopic.take(120), "UTF-8")
        } catch (_: Exception) {
            ""
        }
        if (encoded.isNotBlank() && !sb.contains("google.com/search")) {
            val searchLabel = if (isArabic) "🔍 البحث مباشرة في Google عن \"$cleanTopic\"" else "🔍 Search Google for \"$cleanTopic\""
            sb.append("\n\n[$searchLabel](https://www.google.com/search?q=$encoded)")
        }
        return sb.toString().trim()
    }

    private fun buildMemoryContext(
        memories: List<MemoryEntity>,
        recentConversations: List<Conversation>,
        recentCrossMessages: List<CachedMessageEntity>
    ): String {
        val sb = StringBuilder()
        if (memories.isNotEmpty()) {
            sb.appendLine("Saved personal facts:")
            memories.take(30).forEach { sb.appendLine("- ${it.content}") }
        }
        if (recentConversations.isNotEmpty()) {
            sb.appendLine("Recent conversation titles:")
            recentConversations.take(10).forEach { sb.appendLine("- ${it.title}") }
        }
        if (recentCrossMessages.isNotEmpty()) {
            sb.appendLine("Recent highlights from saved chats:")
            recentCrossMessages.take(8).forEach {
                sb.appendLine("- [${it.role}]: ${it.text.replace('\n', ' ').take(160)}")
            }
        }
        return sb.toString().trim()
    }

    /**
     * Lightweight background memory extractor (online only). Silently returns null on any failure
     * so it never disrupts chat UX or surfaces noisy errors.
     */
    suspend fun extractMemoryFactSilently(userMessage: String, existingMemories: List<String>): String? {
        if (secureKeyStore.getProviderMode() != AiProviderMode.FIREBASE_AI_LOGIC) return null
        if (userMessage.length < 8 || userMessage.length > 600) return null
        return try {
            val prompt = """
                Extract ONE concise, durable personal fact, preference, name, project, or instruction the user explicitly wants remembered from the message below.
                If there is NO durable personal fact worth remembering, reply with exact word: NONE
                Do NOT repeat facts already saved: ${existingMemories.take(15).joinToString(" | ")}
                Message: "$userMessage"
            """.trimIndent()
            val model = createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, "Output only the short fact or NONE.")
            val res = withTimeout(12_000L) { model.generateContent(prompt) }
            val text = res.text?.trim()?.removePrefix("-")?.removePrefix("•")?.trim().orEmpty()
            if (text.isBlank() || text.equals("NONE", ignoreCase = true) || text.length > 180) null else text
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun callFirebaseAiChat(
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean,
        onDelta: (String) -> Unit
    ): Result<String> {
        return try {
            val primary = createTextModel(PRIMARY_MODEL, ThinkingLevel.MEDIUM, systemText)
            val fallback = createTextModel(FALLBACK_MODEL, ThinkingLevel.LOW, systemText)

            val sdkHistory = history
                .filter { it.messageRole == MessageRole.USER || it.messageRole == MessageRole.MODEL }
                .takeLast(40)
                .map { msg ->
                    val role = if (msg.messageRole == MessageRole.USER) "user" else "model"
                    content(role) { text(msg.text) }
                }

            val messageContent = buildMultimodalContent(userPrompt, attachments, isArabic)

            val reply = runWithFallback(primary, fallback) { model ->
                val chat = model.startChat(history = sdkHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onDelta(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (reply.isNotBlank()) Result.success(reply)
            else Result.failure(
                IllegalStateException(
                    if (isArabic) "أعاد النموذج استجابة فارغة." else "Model returned an empty response."
                )
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Result.failure(Exception(formatUserFacingError(e, isArabic), e))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            Result.failure(Exception(formatUserFacingError(e, isArabic), e))
        }
    }

    private fun buildMultimodalContent(
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean
    ): Content = content {
        val images = attachments.filter { !it.isVideo }.take(5)
        for (img in images) {
            val bmp = img.previewBitmap ?: img.bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bmp != null) {
                image(bmp)
            }
        }

        val effectivePrompt = userPrompt.ifBlank {
            when {
                images.size > 1 -> if (isArabic) "حلل هذه الصور بالتفصيل، واقرأ أي نصوص أو معادلات بداخلها، وقارن بينها بوضوح." else "Analyze and compare these images in detail, reading any visible text, equations, or UI elements."
                images.size == 1 -> if (isArabic) "حلل هذه الصورة بالتفصيل، وتعرّف على كل ما فيها واقرأ أي نصوص عربية أو إنجليزية أو مسائل بداخلها." else "Analyze this image in detail, identifying everything inside it and reading any Arabic/English text or equations."
                else -> ""
            }
        }
        text(effectivePrompt)
    }

    // ---------------- 2. Image Generation ----------------

    suspend fun generateImage(
        prompt: String,
        isArabic: Boolean
    ): Result<Bitmap> {
        val mode = secureKeyStore.getProviderMode()
        return when (mode) {
            AiProviderMode.OPENAI_API_KEY -> {
                val key = secureKeyStore.decryptProviderKey(AiProviderMode.OPENAI_API_KEY)
                if (key.isNullOrBlank()) {
                    Result.failure(
                        IllegalStateException(
                            if (isArabic) "لا يوجد مفتاح OpenAI محفوظ محلياً."
                            else "No saved OpenAI API key found."
                        )
                    )
                } else {
                    MultiProviderApiClient.callOpenAiImageGen(httpClient, key, prompt, isArabic)
                }
            }
            AiProviderMode.CUSTOM_API_KEY -> callCustomKeyImageGen(prompt, isArabic)
            // Firebase AI Logic, Claude (uses Gemini image model since Anthropic has no native image gen),
            // and Smart Hybrid (LOCAL_FALLBACK) all generate real downloadable images when online.
            AiProviderMode.FIREBASE_AI_LOGIC,
            AiProviderMode.CLAUDE_API_KEY,
            AiProviderMode.LOCAL_FALLBACK -> try {
                val config = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                }
                val model = Firebase.ai.generativeModel(
                    modelName = IMAGE_MODEL,
                    generationConfig = config
                )
                val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = model.generateContent(prompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                }
                if (bitmap != null) Result.success(bitmap)
                else Result.failure(
                    IllegalStateException(
                        if (isArabic) "لم يُرجِع النموذج أي صورة. تأكد من دعم النموذج أو جرب وصفاً مختلفاً."
                        else "No image was returned by the model. Try a different prompt."
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Result.failure(
                    Exception(
                        if (isArabic) "انتهت مهلة إنشاء الصورة (60 ثانية). تحقق من الإنترنت وأعد المحاولة."
                        else "Image generation timed out after 60 seconds. Check your internet and retry.",
                        e
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                val isAppChk = isAppCheckError(e.message.orEmpty())
                // Try any saved Gemini or OpenAI key first when App Check blocks standalone APKs
                if (isAppChk) {
                    if (secureKeyStore.hasSavedKey(AiProviderMode.CUSTOM_API_KEY)) {
                        val geminiRes = callCustomKeyImageGen(prompt, isArabic)
                        if (geminiRes.isSuccess) return geminiRes
                    }
                    secureKeyStore.decryptProviderKey(AiProviderMode.OPENAI_API_KEY)?.takeIf { it.isNotBlank() }?.let { key ->
                        val openAiRes = MultiProviderApiClient.callOpenAiImageGen(httpClient, key, prompt, isArabic)
                        if (openAiRes.isSuccess) return openAiRes
                    }
                }
                // Zero-API-key real diffusion fallback (translates Arabic prompt accurately first!)
                if (mode == AiProviderMode.LOCAL_FALLBACK || isAppChk || mode == AiProviderMode.CLAUDE_API_KEY) {
                    val freeRes = FreeImageGenHelper.generate(httpClient, prompt, isArabic)
                    if (freeRes.isSuccess) return freeRes
                    return freeRes
                }
                Result.failure(Exception(formatUserFacingError(e, isArabic), e))
            }
        }
    }

    // ---------------- 3. HTML Studio Real Multi-File Generation ----------------

    suspend fun generateOrModifyProject(
        userPrompt: String,
        existingProjectName: String?,
        existingFiles: List<ProjectFile>,
        conversationHistory: List<ChatMessage>,
        profile: UserProfile?,
        isArabic: Boolean
    ): Result<StudioGenerationResult> {
        if (secureKeyStore.getProviderMode() == AiProviderMode.LOCAL_FALLBACK) {
            return Result.failure(
                IllegalStateException(
                    if (isArabic) "استوديو HTML غير متاح في وضع الذكاء الاصطناعي المحلي الاحتياطي. بدّل إلى الوضع السحابي من الإعدادات ← إعداد Gemini API."
                    else "HTML Studio is unavailable in Local Fallback AI mode. Switch to online AI in Settings → Gemini API Setup."
                )
            )
        }
        val isModification = existingFiles.isNotEmpty()
        val systemText = """
            You are Astro HTML Studio, a senior web game, 3D WebGL, interactive app, and frontend architect.
            Generate REAL, RUNNABLE, polished multi-file web projects (HTML, CSS, JS) ready for Android WebView and standalone browsers.
            Rules:
            - Make every game/site/tool actually interactive, responsive for mobile touch screens, and visually crisp.
            - Include touch controls (virtual buttons / swipe / tap) for games so mobile users can play immediately.
            - For 3D experiences, use pure WebGL or self-contained procedural 3D Canvas math so the project works 100% offline with zero broken external CDN scripts.
            - Keep file links strictly relative (e.g. href="style.css", src="app.js") and make sure EVERY referenced file is included in the returned `files` array.
            - Avoid external assets that fail offline; draw sprites/icons with SVG or Canvas API and Web Audio API for optional sound effects.
            - Always include `index.html` as `entryFile` unless another HTML entry is required.
            - When MODIFYING an existing project: preserve existing features and architecture! Modify ONLY the files that need changes, and return the complete updated project file set.
            ${if (profile?.preferredName?.isNotBlank() == true) "User preferred name: ${profile.preferredName}." else ""}
            Respond with STRICT JSON matching the requested schema.
        """.trimIndent()

        val promptBuilder = StringBuilder()
        if (isModification) {
            promptBuilder.appendLine("EXISTING PROJECT: ${existingProjectName ?: "Astro Project"}")
            promptBuilder.appendLine("Modify the existing project carefully without breaking or removing previous features.")
            promptBuilder.appendLine("--- CURRENT FILES ---")
            for (file in existingFiles.take(15)) {
                promptBuilder.appendLine("FILE: ${file.path} (${file.language})")
                promptBuilder.appendLine(file.content.take(20_000))
                promptBuilder.appendLine("--- END FILE ---")
            }
        }
        val recentHistory = conversationHistory.takeLast(6)
        if (recentHistory.isNotEmpty()) {
            promptBuilder.appendLine("--- RECENT CONTEXT ---")
            for (m in recentHistory) {
                promptBuilder.appendLine("${m.role}: ${m.text.take(600)}")
            }
        }
        promptBuilder.appendLine("--- USER REQUEST ---")
        promptBuilder.appendLine(userPrompt)

        return try {
            val jsonString = if (secureKeyStore.getProviderMode() == AiProviderMode.CUSTOM_API_KEY) {
                callCustomKeyStudioJson(systemText, promptBuilder.toString(), isArabic)
            } else {
                val primary = createStudioModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemText)
                val fallback = createStudioModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemText)
                runWithFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = STUDIO_PRIMARY_TIMEOUT_MS,
                    fallbackTimeoutMs = STUDIO_FALLBACK_TIMEOUT_MS
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(promptBuilder.toString()).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            }

            if (jsonString.isBlank()) {
                return Result.failure(
                    IllegalStateException(
                        if (isArabic) "أعاد النموذج نتيجة فارغة." else "Model returned empty JSON."
                    )
                )
            }

            val parsed = parseAndValidateStudioJson(jsonString)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception(formatUserFacingError(e, isArabic), e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Studio generation failed", e)
            if (isAppCheckError(e.message.orEmpty()) && secureKeyStore.hasSavedKey(AiProviderMode.CUSTOM_API_KEY)) {
                return try {
                    val fallbackJson = callCustomKeyStudioJson(systemText, promptBuilder.toString(), isArabic)
                    if (fallbackJson.isNotBlank()) Result.success(parseAndValidateStudioJson(fallbackJson))
                    else Result.failure(Exception(formatUserFacingError(e, isArabic), e))
                } catch (ex: Exception) {
                    Result.failure(Exception(formatUserFacingError(ex, isArabic), ex))
                }
            }
            Result.failure(Exception(formatUserFacingError(e, isArabic), e))
        }
    }

    /**
     * Parses structured JSON directly and performs genuine static validation checks on the
     * generated HTML/CSS/JS bundle before saving.
     */
    private fun parseAndValidateStudioJson(rawJson: String): StudioGenerationResult {
        val clean = rawJson.trim().let { text ->
            // Defensive only for custom BYOK REST mode if fenced
            if (text.startsWith("```")) {
                text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            } else text
        }
        val obj = JSONObject(clean)
        val name = obj.optString("projectName", "Astro Project").trim().ifBlank { "Astro Project" }
        val desc = obj.optString("description", "").trim()
        val type = ProjectType.fromRaw(obj.optString("projectType", "WEBSITE"))
        var entry = obj.optString("entryFile", "index.html").trim().ifBlank { "index.html" }
        val summary = obj.optString("summary", "Generated project").trim()

        val filesArray = obj.optJSONArray("files") ?: JSONArray()
        val files = mutableListOf<VersionFileSnapshot>()
        for (i in 0 until filesArray.length()) {
            val f = filesArray.optJSONObject(i) ?: continue
            val path = f.optString("path", "").trim().removePrefix("./").removePrefix("/")
            if (path.isBlank() || path.contains("..")) continue
            val content = f.optString("content", "")
            val lang = FileLanguage.fromRaw(f.optString("language", FileLanguage.fromPath(path).name))
            files.add(VersionFileSnapshot(path = path, content = content, language = lang.name))
        }

        if (files.isEmpty()) {
            throw IllegalStateException("Generated project did not include any files.")
        }

        val notes = mutableListOf<String>()
        if (files.none { it.path.equals(entry, ignoreCase = true) }) {
            val fallbackHtml = files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }
            if (fallbackHtml != null) {
                entry = fallbackHtml.path
                notes.add("Entry file adjusted to ${fallbackHtml.path}.")
            } else {
                notes.add("No HTML entry file detected.")
            }
        } else {
            notes.add("Verified entry file: $entry")
        }

        // Static reference check for local scripts & stylesheets
        val pathSet = files.map { it.path.lowercase() }.toSet()
        val entryContent = files.firstOrNull { it.path.equals(entry, ignoreCase = true) }?.content.orEmpty()
        val refRegex = Regex("""(?:href|src)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        refRegex.findAll(entryContent).forEach { m ->
            val ref = m.groupValues[1].trim()
            if (!ref.startsWith("http") && !ref.startsWith("data:") && !ref.startsWith("#") && ref.contains(".")) {
                val normalized = ref.removePrefix("./").removePrefix("/").lowercase()
                if (normalized !in pathSet) {
                    notes.add("Missing referenced asset: $ref")
                }
            }
        }

        // Basic JS brace balance sanity check
        files.filter { it.language == FileLanguage.JS.name }.forEach { js ->
            val openBraces = js.content.count { it == '{' }
            val closeBraces = js.content.count { it == '}' }
            if (openBraces != closeBraces) {
                notes.add("Warning: ${js.path} has unmatched braces ({=$openBraces, }=$closeBraces).")
            }
        }

        if (notes.size == 1) notes.add("All local file references verified.")

        return StudioGenerationResult(
            projectName = name,
            description = desc,
            projectType = type,
            entryFile = entry,
            summary = summary,
            files = files,
            validationNotes = notes
        )
    }

    // ---------------- 4. Real API Connection Test ----------------

    suspend fun testConnection(isArabic: Boolean): ConnectionTestResult {
        val mode = secureKeyStore.getProviderMode()
        return when (mode) {
            AiProviderMode.LOCAL_FALLBACK -> ConnectionTestResult(
                true,
                if (isArabic) "الوضع الذكي الهجين جاهز: يفهم الصور ويولد الصور ويتصفح عبر الإنترنت تلقائياً، ويتحول للمحلي عند انقطاع الشبكة."
                else "Smart Hybrid AI ready: supports vision, image generation, and live browsing online, with automatic offline fallback.",
                "hybrid-smart"
            )
            AiProviderMode.OPENAI_API_KEY -> {
                val apiKey = secureKeyStore.decryptProviderKey(AiProviderMode.OPENAI_API_KEY)
                if (apiKey.isNullOrBlank()) {
                    ConnectionTestResult(
                        false,
                        if (isArabic) "لا يوجد مفتاح OpenAI محفوظ محلياً." else "No OpenAI API key saved locally.",
                        "openai"
                    )
                } else {
                    MultiProviderApiClient.testOpenAiKey(httpClient, apiKey, isArabic)
                }
            }
            AiProviderMode.CLAUDE_API_KEY -> {
                val apiKey = secureKeyStore.decryptProviderKey(AiProviderMode.CLAUDE_API_KEY)
                if (apiKey.isNullOrBlank()) {
                    ConnectionTestResult(
                        false,
                        if (isArabic) "لا يوجد مفتاح Claude محفوظ محلياً." else "No Claude API key saved locally.",
                        "claude"
                    )
                } else {
                    MultiProviderApiClient.testClaudeKey(httpClient, apiKey, isArabic)
                }
            }
            AiProviderMode.CUSTOM_API_KEY -> {
                val apiKey = secureKeyStore.decryptApiKey()
                if (apiKey.isNullOrBlank()) {
                    ConnectionTestResult(
                        false,
                        if (isArabic) "لا يوجد مفتاح Gemini API محفوظ محلياً." else "No Gemini API key saved locally.",
                        "custom"
                    )
                } else {
                    testCustomApiKey(apiKey, isArabic)
                }
            }
            AiProviderMode.FIREBASE_AI_LOGIC -> try {
                val model = createTextModel(
                    FALLBACK_MODEL,
                    ThinkingLevel.MINIMAL,
                    "Reply with exactly: OK"
                )
                val res = withTimeout(20_000L) { model.generateContent("Ping") }
                if (!res.text.isNullOrBlank()) {
                    ConnectionTestResult(
                        true,
                        if (isArabic) "الاتصال عبر Firebase AI Logic يعمل بنجاح."
                        else "Connected successfully via Firebase AI Logic.",
                        FALLBACK_MODEL
                    )
                } else {
                    ConnectionTestResult(
                        false,
                        if (isArabic) "عاد رد فارغ من الخدمة." else "Empty response received.",
                        FALLBACK_MODEL
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ConnectionTestResult(false, formatUserFacingError(e, isArabic), FALLBACK_MODEL)
            }
        }
    }

    suspend fun testCustomApiKey(rawKey: String, isArabic: Boolean): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$FALLBACK_MODEL:generateContent"
                val bodyJson = JSONObject().put(
                    "contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                    )
                ).toString()
                val req = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", rawKey.trim())
                    .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        ConnectionTestResult(
                            true,
                            if (isArabic) "مفتاح API صالح والاتصال ناجح." else "API key verified and connected.",
                            FALLBACK_MODEL
                        )
                    } else {
                        val errBody = resp.body?.string().orEmpty()
                        val msg = try {
                            JSONObject(errBody).optJSONObject("error")?.optString("message") ?: errBody
                        } catch (_: Exception) { errBody }
                        ConnectionTestResult(
                            false,
                            "HTTP ${resp.code}: ${msg.take(200)}",
                            FALLBACK_MODEL
                        )
                    }
                }
            } catch (e: Exception) {
                ConnectionTestResult(false, formatUserFacingError(e, isArabic), FALLBACK_MODEL)
            }
        }

    // ---------------- Optional BYOK REST Helpers ----------------

    private suspend fun callCustomKeyGenerate(
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean,
        onDelta: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = secureKeyStore.decryptApiKey()
            ?: return@withContext Result.failure(
                IllegalStateException(if (isArabic) "مفتاح API غير متوفر محلياً." else "No saved API key found.")
            )
        try {
            val contents = JSONArray()
            history.filter { it.messageRole == MessageRole.USER || it.messageRole == MessageRole.MODEL }
                .takeLast(40)
                .forEach { msg ->
                    contents.put(
                        JSONObject()
                            .put("role", if (msg.messageRole == MessageRole.USER) "user" else "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    )
                }

            val parts = JSONArray()
            attachments.filter { !it.isVideo }.take(5).forEach { img ->
                val bytes = img.bytes ?: return@forEach
                parts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", img.mimeType)
                            .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                    )
                )
            }
            parts.put(
                JSONObject().put(
                    "text",
                    userPrompt.ifBlank {
                        if (isArabic) "حلل هذه الصورة بالتفصيل، واقرأ أي نصوص أو معادلات بداخلها."
                        else "Analyze this image in detail and read any text or equations inside it."
                    }
                )
            )
            contents.put(JSONObject().put("role", "user").put("parts", parts))

            val payload = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText))))
                .put("contents", contents)
                .toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$PRIMARY_MODEL:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message") ?: "HTTP ${resp.code}"
                    } catch (_: Exception) { "HTTP ${resp.code}" }
                    return@withContext Result.failure(Exception(msg))
                }
                val text = extractRestText(raw)
                if (text.isNotBlank()) {
                    onDelta(text)
                    Result.success(text)
                } else {
                    Result.failure(Exception(if (isArabic) "أعاد النموذج استجابة فارغة." else "Empty response from model."))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(formatUserFacingError(e, isArabic), e))
        }
    }

    private suspend fun callCustomKeyStudioJson(
        systemText: String,
        prompt: String,
        isArabic: Boolean
    ): String = withContext(Dispatchers.IO) {
        val apiKey = secureKeyStore.decryptApiKey()
            ?: throw IllegalStateException(if (isArabic) "مفتاح API غير متوفر محلياً." else "No saved API key found.")
        val payload = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("maxOutputTokens", 8192))
            .toString()

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$PRIMARY_MODEL:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${raw.take(240)}")
            }
            extractRestText(raw)
        }
    }

    private suspend fun callCustomKeyImageGen(prompt: String, isArabic: Boolean): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            val apiKey = secureKeyStore.decryptApiKey()
                ?: return@withContext Result.failure(
                    IllegalStateException(if (isArabic) "مفتاح API غير متوفر محلياً." else "No saved API key found.")
                )
            try {
                val payload = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("IMAGE")))
                    .toString()
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$IMAGE_MODEL:generateContent")
                    .addHeader("x-goog-api-key", apiKey)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception("HTTP ${resp.code}: ${raw.take(200)}"))
                    }
                    val root = JSONObject(raw)
                    val parts = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                            val dataB64 = inline.optString("data", "")
                            if (dataB64.isNotBlank()) {
                                val bytes = Base64.decode(dataB64, Base64.DEFAULT)
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                if (bmp != null) return@withContext Result.success(bmp)
                            }
                        }
                    }
                    Result.failure(
                        Exception(if (isArabic) "لم يُرجِع النموذج صورة." else "No image returned by model.")
                    )
                }
            } catch (e: Exception) {
                Result.failure(Exception(formatUserFacingError(e, isArabic), e))
            }
        }

    private fun extractRestText(rawJson: String): String {
        val root = JSONObject(rawJson)
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.optJSONObject(i)?.optString("text", "")
            if (!t.isNullOrEmpty()) sb.append(t)
        }
        return sb.toString()
    }
}
