package com.inktone.app.data

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 火山引擎豆包 TTS（声音复刻 2.0），V3 单向流式接口。
 * 和 surfcore 的 voice-cloud 用的是同一套参数：resource 固定 seed-icl-2.0。
 */
object VolcanoTts {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    /** 合成一段文字，返回 mp3 文件（带缓存）。失败抛 IOException。 */
    fun synthesizeToFile(
        cacheDir: File,
        appId: String,
        token: String,
        speaker: String,
        text: String,
        speed: Float = 1.0f
    ): File {
        val key = md5("$speaker|$speed|$text")
        val out = File(cacheDir, "tts_$key.mp3")
        if (out.exists() && out.length() > 1024) return out

        val body = JSONObject().apply {
            put("user", JSONObject().put("uid", "inktone"))
            put(
                "req_params",
                JSONObject().apply {
                    put("text", text)
                    put("speaker", speaker)
                    put(
                        "audio_params",
                        JSONObject().apply {
                            put("format", "mp3")
                            put("sample_rate", 24000)
                            put("speed_ratio", speed.toDouble())
                        }
                    )
                }
            )
        }

        val request = Request.Builder()
            .url("https://openspeech.bytedance.com/api/v3/tts/unidirectional")
            .header("X-Api-App-Key", appId)
            .header("X-Api-Access-Key", token)
            .header("X-Api-Resource-Id", "seed-icl-2.0")
            .header("X-Api-Request-Id", UUID.randomUUID().toString())
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("TTS HTTP ${response.code}")

            val audio = ByteArrayOutputStream()
            var err: String? = null
            for (line in text.lines()) {
                val t = line.trim()
                if (!t.startsWith("{")) continue
                runCatching {
                    val json = JSONObject(t)
                    val code = json.optInt("code", 0)
                    if (code != 0 && code != 20000000) {
                        err = json.optString("message", "code=$code")
                    } else {
                        val data = json.optString("data")
                        if (data.isNotEmpty()) audio.write(Base64.decode(data, Base64.DEFAULT))
                    }
                }
            }
            err?.let { throw IOException("TTS 失败：$it") }
            val bytes = audio.toByteArray()
            if (bytes.isEmpty()) throw IOException("TTS 返回空音频")
            cacheDir.mkdirs()
            out.writeBytes(bytes)
            return out
        }
    }

    private fun md5(s: String): String =
        java.security.MessageDigest.getInstance("MD5")
            .digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
