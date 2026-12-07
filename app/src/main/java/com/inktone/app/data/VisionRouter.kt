package com.inktone.app.data

import android.util.Base64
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
 * 免费识图兜底：照 dsh-vision-router 的思路，走公开的匿名视觉端点（OVH kepler）。
 * 免 Key、免登录，用来给「没有视觉模型的供应商」（比如 DeepSeek）补一双眼睛。
 *
 * 注意：图片会被发送到这个云端端点，涉密/隐私内容不要用。
 */
object VisionRouter {

    private const val ENDPOINT = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions"
    private val MODELS = listOf("Qwen2.5-VL-72B-Instruct")

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    /** 返回一段中文画面描述；全部失败返回 null（不算致命错误）。 */
    suspend fun describe(
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg",
        prompt: String = "请用中文描述这张图：先逐字读出你能看清的文字，再说明画面内容、风格和大致构图。不要编造看不清的部分。"
    ): String? = withContext(Dispatchers.IO) {
        val dataUrl = "data:$mimeType;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        var lastError = ""
        for (attempt in 0..2) {
          for (model in MODELS) {
            val result = runCatching {
                val messages = JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", JSONArray().apply {
                            put(JSONObject().apply { put("type", "text"); put("text", prompt) })
                            put(
                                JSONObject().apply {
                                    put("type", "image_url")
                                    put("image_url", JSONObject().put("url", dataUrl))
                                }
                            )
                        })
                    }
                )
                val body = JSONObject().apply {
                    put("model", model)
                    put("messages", messages)
                    put("max_tokens", 600)
                }
                val request = Request.Builder()
                    .url(ENDPOINT)
                    .header("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    JSONObject(text).getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content")
                }
            }
            val ok = result.getOrNull()?.takeIf { it.isNotBlank() }
            if (ok != null) return@withContext ok.trim()
            lastError = result.exceptionOrNull()?.message ?: "unknown"
          }
          // 429 / 5xx 就退避重试一次，免费端点常被限流
          if (lastError.contains("429") || lastError.contains("HTTP 5")) {
              kotlinx.coroutines.delay(1200L * (attempt + 1))
          } else break
        }
        null
    }
}
