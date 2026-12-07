package com.inktone.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 统一的 AI 调用出口：所有服务商都是 OpenAI 兼容的 /chat/completions。 */
object AiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    class AiException(message: String) : Exception(message)

    data class Turn(val role: String, val content: String)

    /** 多轮对话。失败抛 AiException，调用方负责提示。 */
    suspend fun chat(
        provider: AiProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Turn>,
        temperature: Double = 0.8,
        maxTokens: Int = 1200
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray()
        messages.put(JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        })
        history.forEach { t ->
            messages.put(JSONObject().apply {
                put("role", t.role)
                put("content", t.content)
            })
        }

        val body = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", false)
        }

        val request = Request.Builder()
            .url(provider.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AiException("${provider.name} 请求失败：HTTP ${response.code}\n${text.take(300)}")
            }
            runCatching {
                JSONObject(text)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            }.getOrElse { throw AiException("${provider.name} 返回格式异常：${text.take(200)}") }
        }
    }

    /** 单轮任务（比如整理知识卡片），system 只放任务说明。 */
    suspend fun oneShot(
        provider: AiProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.4,
        maxTokens: Int = 2000
    ): String = chat(
        provider = provider,
        apiKey = apiKey,
        model = model,
        systemPrompt = systemPrompt,
        history = listOf(Turn("user", userPrompt)),
        temperature = temperature,
        maxTokens = maxTokens
    )

    /** 带图片的一轮：content 用数组格式（OpenAI 兼容）。 */
    suspend fun chatWithImage(
        provider: AiProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Turn>,
        userText: String,
        imageBase64: String,
        mimeType: String = "image/jpeg",
        temperature: Double = 0.8,
        maxTokens: Int = 1200
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray()
        messages.put(JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        })
        history.forEach { t ->
            messages.put(JSONObject().apply {
                put("role", t.role)
                put("content", t.content)
            })
        }
        val parts = JSONArray()
        parts.put(JSONObject().apply {
            put("type", "text")
            put("text", userText.ifBlank { "看看这张图。" })
        })
        parts.put(JSONObject().apply {
            put("type", "image_url")
            put("image_url", JSONObject().put("url", "data:$mimeType;base64,$imageBase64"))
        })
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", parts)
        })

        val body = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", false)
        }

        val request = Request.Builder()
            .url(provider.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AiException("${provider.name} 请求失败：HTTP ${response.code}\n${text.take(300)}")
            }
            runCatching {
                JSONObject(text).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
            }.getOrElse { throw AiException("${provider.name} 返回格式异常：${text.take(200)}") }
        }
    }

    /** 把上下文压成一句时间前缀，避免模型不知道今天是几号。 */
    fun timePrefix(): String =
        SimpleDateFormat("yyyy年M月d日 EEEE HH:mm", Locale.CHINA).format(Date())

    /** 当前是否可用（有 Key）。 */
    fun available(context: Context): Boolean =
        AiKeyStore.apiKey(context, AiKeyStore.currentProvider(context)) != null
}
