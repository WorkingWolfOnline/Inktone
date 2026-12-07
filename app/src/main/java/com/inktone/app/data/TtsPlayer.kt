package com.inktone.app.data

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 听书播放器：把一段文本切成小块，一块一块读。
 *
 * - 火山引擎：先合成 mp3 再播，提前合成下一块
 * - 系统朗读：直接交给 TextToSpeech 播，播完接着下一块
 */
object TtsPlayer {

    var isPlaying by mutableStateOf(false)
        private set
    var isPreparing by mutableStateOf(false)
        private set
    var index by mutableStateOf(0)
        private set
    var total by mutableStateOf(0)
        private set
    var title by mutableStateOf("")
        private set
    var errorText by mutableStateOf<String?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var chunks: List<String> = emptyList()
    private var mp: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var context: Context? = null
    private var prepared: MutableMap<Int, File> = mutableMapOf()

    fun start(context: Context, title: String, text: String, onFinish: (() -> Unit)? = null) {
        stopInternal()
        this.context = context.applicationContext
        this.title = title
        chunks = splitToChunks(text)
        total = chunks.size
        index = 0
        errorText = null
        if (chunks.isEmpty()) {
            errorText = "这段没有可读的文字"
            return
        }
        finishCallback = onFinish
        runCatching { com.inktone.app.TtsService.start(context) }
        playCurrent()
    }

    private var finishCallback: (() -> Unit)? = null

    fun pause() {
        if (!isPlaying) return
        runCatching { mp?.pause() }
        if (tts != null) runCatching { tts?.stop() }
        isPlaying = false
    }

    fun resume() {
        if (chunks.isEmpty()) return
        val m = mp
        if (m != null) {
            runCatching {
                m.start()
                isPlaying = true
            }
            return
        }
        playCurrent()
    }

    fun stop() {
        val ctx = context
        stopInternal()
        if (ctx != null) runCatching { com.inktone.app.TtsService.stop(ctx) }
    }

    private fun stopInternal() {
        runCatching { mp?.release() }
        mp = null
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        isPlaying = false
        isPreparing = false
        chunks = emptyList()
        prepared.clear()
        total = 0
        index = 0
    }

    private fun playCurrent() {
        val ctx = context ?: return
        val text = chunks.getOrNull(index) ?: run {
            isPlaying = false
            finishCallback?.invoke()
            return
        }

        if (TtsPrefs.engine(ctx) == TtsPrefs.ENGINE_VOLCANO && TtsPrefs.volcanoReady(ctx)) {
            playVolcano(ctx, text)
        } else {
            playSystem(ctx, text)
        }
    }

    private fun next() {
        index += 1
        if (index >= total) {
            val cb = finishCallback
            finishCallback = null
            stopInternal()
            cb?.invoke()
            return
        }
        playCurrent()
    }

    // ---------- 火山 ----------

    private fun playVolcano(ctx: Context, text: String) {
        val cached = prepared[index]
        if (cached != null && cached.exists()) {
            startMp(cached)
            prefetch(index + 1)
            return
        }
        isPreparing = true
        scope.launch {
            runCatching {
                VolcanoTts.synthesizeToFile(
                    cacheDir = ttsCache(ctx),
                    appId = TtsPrefs.appId(ctx),
                    token = TtsPrefs.token(ctx),
                    speaker = TtsPrefs.speaker(ctx),
                    text = text,
                    speed = TtsPrefs.rate(ctx)
                )
            }.onSuccess { f ->
                isPreparing = false
                prepared[index] = f
                startMp(f)
                prefetch(index + 1)
            }.onFailure { e ->
                isPreparing = false
                errorText = e.message ?: "合成失败"
                // 失败就跳过这一块，继续下一块，别让整本书卡死
                next()
            }
        }
    }

    private fun prefetch(i: Int) {
        val ctx = context ?: return
        val text = chunks.getOrNull(i) ?: return
        if (prepared.containsKey(i)) return
        scope.launch {
            runCatching {
                VolcanoTts.synthesizeToFile(
                    cacheDir = ttsCache(ctx),
                    appId = TtsPrefs.appId(ctx),
                    token = TtsPrefs.token(ctx),
                    speaker = TtsPrefs.speaker(ctx),
                    text = text,
                    speed = TtsPrefs.rate(ctx)
                )
            }.onSuccess { prepared[i] = it }
        }
    }

    private fun startMp(file: File) {
        runCatching {
            mp?.release()
            mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
                setOnCompletionListener { next() }
            }
            isPlaying = true
        }.onFailure {
            errorText = "播放失败"
            next()
        }
    }

    // ---------- 系统朗读 ----------

    private fun playSystem(ctx: Context, text: String) {
        val engine = tts ?: run {
            isPreparing = true
            var instance: TextToSpeech? = null
            instance = TextToSpeech(ctx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts = instance
                    instance?.language = java.util.Locale.CHINA
                    instance?.setSpeechRate(TtsPrefs.rate(ctx))
                    instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            isPlaying = true
                            isPreparing = false
                        }

                        override fun onDone(utteranceId: String?) {
                            next()
                        }

                        @Deprecated("old api")
                        override fun onError(utteranceId: String?) {
                            errorText = "系统朗读出错"
                            next()
                        }
                    })
                    instance?.speak(text, TextToSpeech.QUEUE_FLUSH, null, index.toString())
                } else {
                    isPreparing = false
                    errorText = "这台手机没有系统朗读，去设置里配火山引擎"
                }
            }
            return
        }
        engine.setSpeechRate(TtsPrefs.rate(ctx))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, index.toString())
        isPlaying = true
    }

    // ---------- 工具 ----------

    private fun ttsCache(ctx: Context): File = File(ctx.cacheDir, "tts").apply { mkdirs() }

    /** 按句末标点切块，每块 ≤120 字，太短的和后面合并。 */
    fun splitToChunks(text: String, maxLen: Int = 120): List<String> {
        val clean = text.replace("\r", "").replace(Regex("\n{3,}"), "\n\n").trim()
        if (clean.isBlank()) return emptyList()

        val sentences = mutableListOf<String>()
        val sb = StringBuilder()
        for (ch in clean) {
            sb.append(ch)
            if (ch in "。！？；…\n" && sb.length >= 8) {
                sentences += sb.toString().trim()
                sb.clear()
            }
        }
        if (sb.isNotBlank()) sentences += sb.toString().trim()

        val out = mutableListOf<String>()
        var buf = StringBuilder()
        for (s in sentences) {
            if (s.isBlank()) continue
            if (buf.length + s.length > maxLen && buf.isNotEmpty()) {
                out += buf.toString()
                buf = StringBuilder()
            }
            if (s.length > maxLen) {
                // 超长句硬切
                var i = 0
                while (i < s.length) {
                    val end = minOf(i + maxLen, s.length)
                    out += s.substring(i, end)
                    i = end
                }
            } else {
                buf.append(s)
            }
        }
        if (buf.isNotEmpty()) out += buf.toString()
        return out.filter { it.isNotBlank() }
    }
}
