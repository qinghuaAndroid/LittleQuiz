package com.example.widgetapp.quiz

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Validates user-entered credentials with a tiny chat completion before saving them. */
class QuizAiSettingsVerifier(
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun verify(settings: QuizAiSettings): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            check(settings.isUsable) { OpenAiCompatibleQuizAiRepository.MISSING_KEY_MESSAGE }
            val payload = JSONObject()
                .put("model", settings.resolvedModel)
                .put("temperature", 0.0)
                .put("max_tokens", 8)
                .put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", "ping")),
                )
                .toString()
            val request = Request.Builder()
                .url(settings.resolvedBaseUrl.trimEnd('/') + "/chat/completions")
                .header("Authorization", "Bearer ${settings.apiKey.trim()}")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val detail = response.body.string().take(200)
                    throw IllegalStateException("AI 服务请求失败（${response.code}）：$detail")
                }
            }
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
