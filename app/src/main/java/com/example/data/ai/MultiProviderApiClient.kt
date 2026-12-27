package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.AttachedMedia
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val OPENAI_PRIMARY_MODEL = "gpt-4o"
private const val OPENAI_FALLBACK_MODEL = "gpt-4o-mini"
private const val OPENAI_IMAGE_MODEL = "dall-e-3"
private const val CLAUDE_PRIMARY_MODEL = "claude-sonnet-4-20250514"
private const val CLAUDE_FALLBACK_MODEL = "claude-3-5-sonnet-latest"

/**
 * Direct HTTPS client for user-provided OpenAI (ChatGPT) and Anthropic (Claude) API keys.
 * Supports deep text reasoning, multi-image vision analysis, browsing-augmented replies,
 * OpenAI image generation, and real API connection testing.
 */
object MultiProviderApiClient {

    suspend fun callOpenAiChat(
        httpClient: OkHttpClient,
        apiKey: String,
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean,
        onDelta: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val models = listOf(OPENAI_PRIMARY_MODEL, OPENAI_FALLBACK_MODEL)
        var lastError: Exception? = null

        for (model in models) {
            try {
                val messages = JSONArray()
                messages.put(JSONObject().put("role", "system").put("content", systemText))
                history.filter { it.messageRole == MessageRole.USER || it.messageRole == MessageRole.MODEL }
                    .takeLast(40)
                    .forEach { msg ->
                        messages.put(
                            JSONObject()
                                .put("role", if (msg.messageRole == MessageRole.USER) "user" else "assistant")
                                .put("content", msg.text)
                        )
                    }

                val images = attachments.filter { !it.isVideo && it.bytes != null }.take(5)
                if (images.isNotEmpty()) {
                    val userParts = JSONArray()
                    userParts.put(
                        JSONObject()
                            .put("type", "text")
                            .put(
                                "text",
                                userPrompt.ifBlank {
                                    if (isArabic) "حلل هذه الصورة بالتفصيل واشرح كل ما يظهر فيها."
                                    else "Analyze this image in detail and explain everything inside it."
                                }
                            )
                    )
                    images.forEach { img ->
                        val b64 = Base64.encodeToString(img.bytes!!, Base64.NO_WRAP)
                        userParts.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:${img.mimeType};base64,$b64"))
                        )
                    }
                    messages.put(JSONObject().put("role", "user").put("content", userParts))
                } else {
                    messages.put(JSONObject().put("role", "user").put("content", userPrompt))
                }

                val payload = JSONObject()
                    .put("model", model)
                    .put("messages", messages)
                    .toString()

                val req = Request.Builder()
                    .url("https://api.openai.com/v1/chat/completions")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = extractErrorMessage(raw, resp.code)
                        if (resp.code == 404 || resp.code == 429 || resp.code >= 500) {
                            lastError = Exception(msg)
                            return@use
                        }
                        return@withContext Result.failure(Exception("OpenAI: $msg"))
                    }
                    val text = JSONObject(raw)
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content", "")
                        .orEmpty()
                        .trim()
                    if (text.isNotBlank()) {
                        onDelta(text)
                        return@withContext Result.success(text)
                    }
                    lastError = Exception(if (isArabic) "عاد رد فارغ من OpenAI." else "Empty response from OpenAI.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: Exception(if (isArabic) "تعذر الاتصال بـ OpenAI." else "OpenAI request failed."))
    }

    suspend fun callOpenAiImageGen(
        httpClient: OkHttpClient,
        apiKey: String,
        prompt: String,
        isArabic: Boolean
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("model", OPENAI_IMAGE_MODEL)
                .put("prompt", prompt)
                .put("n", 1)
                .put("size", "1024x1024")
                .put("response_format", "b64_json")
                .toString()

            val req = Request.Builder()
                .url("https://api.openai.com/v1/images/generations")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("OpenAI Image: ${extractErrorMessage(raw, resp.code)}"))
                }
                val b64 = JSONObject(raw)
                    .optJSONArray("data")
                    ?.optJSONObject(0)
                    ?.optString("b64_json", "")
                    .orEmpty()
                if (b64.isBlank()) {
                    return@withContext Result.failure(
                        Exception(if (isArabic) "لم يُرجِع OpenAI أي صورة." else "OpenAI did not return an image.")
                    )
                }
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) Result.success(bmp)
                else Result.failure(Exception(if (isArabic) "تعذر فك تشفير الصورة." else "Failed to decode generated image."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testOpenAiKey(
        httpClient: OkHttpClient,
        apiKey: String,
        isArabic: Boolean
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("model", OPENAI_FALLBACK_MODEL)
                .put("max_tokens", 8)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
                .toString()
            val req = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    ConnectionTestResult(
                        true,
                        if (isArabic) "مفتاح ChatGPT / OpenAI صالح ومتصل بنجاح!" else "OpenAI / ChatGPT key verified and connected!",
                        OPENAI_PRIMARY_MODEL
                    )
                } else {
                    val msg = extractErrorMessage(resp.body?.string().orEmpty(), resp.code)
                    ConnectionTestResult(false, "OpenAI: $msg", OPENAI_FALLBACK_MODEL)
                }
            }
        } catch (e: Exception) {
            ConnectionTestResult(false, e.message ?: "OpenAI connection error", OPENAI_FALLBACK_MODEL)
        }
    }

    suspend fun callClaudeChat(
        httpClient: OkHttpClient,
        apiKey: String,
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachments: List<AttachedMedia>,
        isArabic: Boolean,
        onDelta: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val models = listOf(CLAUDE_PRIMARY_MODEL, CLAUDE_FALLBACK_MODEL)
        var lastError: Exception? = null

        for (model in models) {
            try {
                val messages = JSONArray()
                // Claude requires alternating user/assistant messages starting with user
                val cleanHistory = history.filter { it.messageRole == MessageRole.USER || it.messageRole == MessageRole.MODEL }.takeLast(30)
                var lastRole = ""
                for (msg in cleanHistory) {
                    val role = if (msg.messageRole == MessageRole.USER) "user" else "assistant"
                    if (messages.length() == 0 && role != "user") continue
                    if (role == lastRole) continue
                    messages.put(JSONObject().put("role", role).put("content", msg.text))
                    lastRole = role
                }
                if (lastRole == "user" && messages.length() > 0) {
                    messages.remove(messages.length() - 1)
                }

                val images = attachments.filter { !it.isVideo && it.bytes != null }.take(5)
                if (images.isNotEmpty()) {
                    val parts = JSONArray()
                    images.forEach { img ->
                        val b64 = Base64.encodeToString(img.bytes!!, Base64.NO_WRAP)
                        parts.put(
                            JSONObject()
                                .put("type", "image")
                                .put(
                                    "source",
                                    JSONObject()
                                        .put("type", "base64")
                                        .put("media_type", img.mimeType)
                                        .put("data", b64)
                                )
                        )
                    }
                    parts.put(
                        JSONObject()
                            .put("type", "text")
                            .put(
                                "text",
                                userPrompt.ifBlank {
                                    if (isArabic) "حلل هذه الصورة بالتفصيل واشرح كل ما يظهر فيها."
                                    else "Analyze this image in detail and explain everything inside it."
                                }
                            )
                    )
                    messages.put(JSONObject().put("role", "user").put("content", parts))
                } else {
                    messages.put(JSONObject().put("role", "user").put("content", userPrompt))
                }

                val payload = JSONObject()
                    .put("model", model)
                    .put("max_tokens", 4096)
                    .put("system", systemText)
                    .put("messages", messages)
                    .toString()

                val req = Request.Builder()
                    .url("https://api.anthropic.com/v1/messages")
                    .addHeader("x-api-key", apiKey.trim())
                    .addHeader("anthropic-version", "2023-06-01")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = extractErrorMessage(raw, resp.code)
                        if (resp.code == 404 || resp.code == 429 || resp.code >= 500) {
                            lastError = Exception(msg)
                            return@use
                        }
                        return@withContext Result.failure(Exception("Claude: $msg"))
                    }
                    val contentArr = JSONObject(raw).optJSONArray("content")
                    val sb = StringBuilder()
                    if (contentArr != null) {
                        for (i in 0 until contentArr.length()) {
                            val block = contentArr.optJSONObject(i) ?: continue
                            if (block.optString("type") == "text") {
                                sb.append(block.optString("text", ""))
                            }
                        }
                    }
                    val text = sb.toString().trim()
                    if (text.isNotBlank()) {
                        onDelta(text)
                        return@withContext Result.success(text)
                    }
                    lastError = Exception(if (isArabic) "عاد رد فارغ من Claude." else "Empty response from Claude.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: Exception(if (isArabic) "تعذر الاتصال بـ Claude." else "Claude request failed."))
    }

    suspend fun testClaudeKey(
        httpClient: OkHttpClient,
        apiKey: String,
        isArabic: Boolean
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("model", CLAUDE_FALLBACK_MODEL)
                .put("max_tokens", 12)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
                .toString()
            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", "2023-06-01")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    ConnectionTestResult(
                        true,
                        if (isArabic) "مفتاح Claude / Anthropic صالح ومتصل بنجاح!" else "Claude / Anthropic key verified and connected!",
                        CLAUDE_PRIMARY_MODEL
                    )
                } else {
                    val msg = extractErrorMessage(resp.body?.string().orEmpty(), resp.code)
                    ConnectionTestResult(false, "Claude: $msg", CLAUDE_FALLBACK_MODEL)
                }
            }
        } catch (e: Exception) {
            ConnectionTestResult(false, e.message ?: "Claude connection error", CLAUDE_FALLBACK_MODEL)
        }
    }

    private fun extractErrorMessage(raw: String, code: Int): String = try {
        val obj = JSONObject(raw)
        obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: obj.optString("message")?.takeIf { it.isNotBlank() }
            ?: "HTTP $code"
    } catch (_: Exception) {
        "HTTP $code"
    }
}
