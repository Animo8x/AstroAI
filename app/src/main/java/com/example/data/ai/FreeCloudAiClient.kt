package com.example.data.ai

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
import java.util.concurrent.TimeUnit

/**
 * Zero-API-key real LLM client (`text.pollinations.ai/openai`, anonymous tier)
 * used in Smart Hybrid / Local mode when Firebase App Check is unavailable on standalone APKs
 * and no user API key is configured.
 *
 * Understands ALL Arabic dialects (Gulf/Saudi, Egyptian, Levantine, Iraqi, Yemeni, Sudanese,
 * Maghrebi, Arabizi), Modern Standard Arabic, and English — generating genuine, dynamic,
 * non-canned answers tailored strictly to the user's prompt, real image OCR/labels, or
 * real live multi-website search results.
 */
object FreeCloudAiClient {

    private const val ENDPOINT = "https://text.pollinations.ai/openai"

    suspend fun chat(
        baseClient: OkHttpClient,
        systemText: String,
        history: List<ChatMessage>,
        userPrompt: String,
        extraContextBlock: String? = null,
        onDelta: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = baseClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        try {
            val messages = JSONArray()
            messages.put(JSONObject().put("role", "system").put("content", systemText))

            history
                .filter { it.messageRole == MessageRole.USER || it.messageRole == MessageRole.MODEL }
                .takeLast(14)
                .forEach { msg ->
                    messages.put(
                        JSONObject()
                            .put("role", if (msg.messageRole == MessageRole.USER) "user" else "assistant")
                            .put("content", msg.text.take(1200))
                    )
                }

            val finalUserMessage = if (!extraContextBlock.isNullOrBlank()) {
                "$extraContextBlock\n\nUser request:\n${userPrompt.ifBlank { "Analyze and respond clearly." }}"
            } else {
                userPrompt
            }
            messages.put(JSONObject().put("role", "user").put("content", finalUserMessage))

            val payload = JSONObject()
                .put("model", "openai")
                .put("messages", messages)
                .toString()

            val req = Request.Builder()
                .url(ENDPOINT)
                .addHeader("Content-Type", "application/json")
                .addHeader("User-Agent", "AstroAI/4.1 (Android)")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("FREE_LLM_HTTP_${resp.code}"))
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
                    Result.success(text)
                } else {
                    Result.failure(Exception("FREE_LLM_EMPTY"))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
