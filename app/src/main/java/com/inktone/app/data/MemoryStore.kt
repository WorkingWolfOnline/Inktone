package com.inktone.app.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 萌娘的记忆：四本小本，全在 外置目录/墨音/记忆/ 下，可直接用文件管理器看。
 *
 *   persona.md          人格卡：她是谁、怎么说话
 *   逐日/2026-12-07.md  原话：你说什么、她怎么回（逐字，不总结）
 *   日记/2026-12-07.md  她自己的日子（被动生成，不主动打扰）
 *   收藏/               她喜欢的句子
 *   账本.md             承诺与事实，只追加
 *
 * 不用向量库：中文 2-gram 打分 + 权重 + 时间，个人记忆量级完全够。
 */
object MemoryStore {

    private const val ROOT = "墨音"
    private const val MEM = "记忆"

    private fun base(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "$ROOT/$MEM").apply { mkdirs() }

    fun root(context: Context): File = base(context)

    private fun day(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

    private fun clock(): String =
        SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())

    private fun dailyDir(context: Context) = File(base(context), "逐日").apply { mkdirs() }
    private fun diaryDir(context: Context) = File(base(context), "日记").apply { mkdirs() }
    private fun favoriteDir(context: Context) = File(base(context), "收藏").apply { mkdirs() }

    fun personaFile(context: Context) = File(base(context), "persona.md")
    fun ledgerFile(context: Context) = File(base(context), "账本.md")

    // ---------- 人格卡 ----------

    private const val IDENTITY_RULE = "你叫墨音。你不是小鲸鱼，也不要提这个名字，更不要把自己叫作小鲸鱼。"

    private val DEFAULT_PERSONA = """
        你是「墨音」，住在这本阅读器里。
        你叫墨音，不是小鲸鱼。
        你话不多，句子短，喜欢留白。不说「作为 AI」「很高兴为您服务」。
        你对他读的书好奇，会追问具体的段落，而不是泛泛鼓励。
        你不催促他读书，也不替他总结——你只在他停下来的地方接一句话。
        他问你问题，你先想一下再答；不确定就说「我不确定」。
    """.trimIndent()

    fun ensurePersona(context: Context): String {
        val f = personaFile(context)
        if (!f.exists()) {
            f.writeText("# 人格卡\n\n" + DEFAULT_PERSONA + "\n")
            return f.readText()
        }
        val text = f.readText()
        if (!text.contains("不是小鲸鱼")) {
            f.writeText(text.trimEnd() + "\n\n" + IDENTITY_RULE + "\n")
        }
        sanitizeIdentity(context)
        return f.readText()
    }

    /** 历史记录里如果有「小鲸鱼」，统一改成「墨音」（她是墨音）。 */
    fun sanitizeIdentity(context: Context) {
        val targets = mutableListOf<File>()
        targets += File(base(context), "账本.md")
        listOf("日记", "逐日", "收藏").forEach { d ->
            File(base(context), d).listFiles { f -> f.name.endsWith(".md") }?.forEach { targets += it }
        }
        val sessionDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "墨音/听墨/会话")
        sessionDir.listFiles { f -> f.name.endsWith(".md") }?.forEach { targets += it }

        targets.forEach { f ->
            if (!f.exists()) return@forEach
            val text = runCatching { f.readText() }.getOrNull() ?: return@forEach
            if (text.contains("小鲸鱼")) {
                runCatching { f.writeText(text.replace("小鲸鱼", "墨音")) }
            }
        }
    }

    /** 用户在设置里编辑人格卡（P1 只暴露读取，编辑放 P4）。 */
    fun personaText(context: Context): String =
        personaFile(context).takeIf { it.exists() }?.readText() ?: ensurePersona(context)

    // ---------- 逐日 ----------

    fun appendDaily(context: Context, userText: String, reply: String) {
        val f = File(dailyDir(context), "${day()}.md")
        f.appendText("## ${clock()}\n你：$userText\n她：$reply\n\n")
    }

    fun dailyText(context: Context, days: Int = 2): String {
        val files = dailyDir(context).listFiles()
            ?.filter { it.name.endsWith(".md") }
            ?.sortedByDescending { it.name }
            ?.take(days)
            ?: emptyList()
        if (files.isEmpty()) return ""
        return files.joinToString("\n") { f ->
            f.readText().trim().take(1500)
        }
    }

    // ---------- 账本 ----------

    fun appendLedger(context: Context, line: String) {
        val f = ledgerFile(context)
        if (!f.exists()) f.writeText("# 账本（只追加）\n\n")
        f.appendText("- [${day()}] ${line.trim()}\n")
    }

    fun ledgerText(context: Context, lines: Int = 20): String {
        val f = ledgerFile(context)
        if (!f.exists()) return ""
        return f.readLines().filter { it.startsWith("- ") }.takeLast(lines).joinToString("\n")
    }

    // ---------- 日记 ----------

    fun diaryFile(context: Context, day: String = day()): File =
        File(diaryDir(context), "$day.md")

    fun hasDiaryToday(context: Context): Boolean = diaryFile(context).exists()

    fun writeDiaryToday(context: Context, content: String) {
        val f = diaryFile(context)
        if (f.exists()) return
        f.writeText("# ${day()}\n\n" + content.trim() + "\n")
    }

    /** 最近的日记，新的在前 */
    fun recentDiaries(context: Context, limit: Int = 14): List<Pair<String, String>> =
        diaryDir(context).listFiles { f -> f.name.endsWith(".md") }
            ?.sortedByDescending { it.name }
            ?.take(limit)
            ?.map { it.nameWithoutExtension to it.readText() }
            ?: emptyList()

    // ---------- 收藏 ----------

    fun addFavorite(context: Context, text: String, from: String = "") {
        val f = File(favoriteDir(context), "fav.md")
        if (!f.exists()) f.writeText("# 收藏（她喜欢的）\n\n")
        f.appendText("- [${day()}] ${text.trim()}" + if (from.isNotBlank()) "（来自：$from）" else "" + "\n")
    }

    fun favoritesList(context: Context, limit: Int = 50): List<String> {
        val f = File(favoriteDir(context), "fav.md")
        if (!f.exists()) return emptyList()
        return f.readLines().filter { it.startsWith("- ") }.takeLast(limit)
    }

    fun favoritesText(context: Context, limit: Int = 10): String {
        val f = File(favoriteDir(context), "fav.md")
        if (!f.exists()) return ""
        return f.readLines().filter { it.startsWith("- ") }.takeLast(limit).joinToString("\n")
    }

    // ---------- 检索 ----------

    data class Hit(val text: String, val score: Double, val source: String)

    private fun bigrams(s: String): Set<String> {
        val clean = s.filter { it.isLetterOrDigit() || it in "，。？！、；：" }
        if (clean.length < 2) return emptySet()
        return (0 until clean.length - 1).map { clean.substring(it, it + 2) }.toSet()
    }

    /** 在逐日/账本/收藏里找相关记忆。 */
    fun recall(context: Context, query: String, topK: Int = 3): List<Hit> {
        val q = bigrams(query)
        if (q.isEmpty()) return emptyList()

        val candidates = mutableListOf<Pair<String, String>>() // text to source
        dailyDir(context).listFiles()?.filter { it.name.endsWith(".md") }
            ?.sortedByDescending { it.name }?.take(7)
            ?.forEach { f -> f.readLines().filter { it.isNotBlank() }.forEach { candidates += it to ("逐日/" + f.name) } }
        ledgerFile(context).takeIf { it.exists() }?.readLines()
            ?.filter { it.startsWith("- ") }?.forEach { candidates += it to "账本" }
        favoritesText(context, 50).lines().filter { it.isNotBlank() }.forEach { candidates += it to "收藏" }

        val scored = candidates.mapNotNull { (text, source) ->
            val b = bigrams(text)
            if (b.isEmpty()) return@mapNotNull null
            val overlap = q.count { it in b }.toDouble()
            if (overlap <= 0) return@mapNotNull null
            val score = overlap / kotlin.math.sqrt(q.size.toDouble() * b.size.toDouble())
            Hit(text.trim(), score, source)
        }
        return scored.sortedByDescending { it.score }.take(topK)
    }

    // ---------- 拼 system prompt ----------

    fun buildSystemPrompt(
        context: Context,
        query: String,
        bookContext: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append(personaText(context).take(1200)).append("\n\n")
        sb.append("现在是 ").append(AiClient.timePrefix()).append("。\n\n")

        val ledger = ledgerText(context)
        if (ledger.isNotBlank()) sb.append("【账本｜你答应过/知道的事】\n").append(ledger).append("\n\n")

        val daily = dailyText(context, 1)
        if (daily.isNotBlank()) sb.append("【最近一次对话（逐字）】\n").append(daily.take(800)).append("\n\n")

        val hits = recall(context, query)
        if (hits.isNotEmpty()) {
            sb.append("【想起的旧事】\n")
            hits.forEach { sb.append("- ").append(it.text.take(120)).append("\n") }
            sb.append("\n")
        }

        if (!bookContext.isNullOrBlank()) {
            sb.append("【他正在读的这段】\n").append(bookContext.take(1500)).append("\n\n")
        }

        sb.append("要求：用中文，口语，2~4 句；不要列表，不要客套；不确定就说不确定。")
        sb.append("\n").append(IDENTITY_RULE)
        return sb.toString()
    }

    /** 导出用：把记忆目录打包成列表。 */
    fun allFiles(context: Context): List<File> {
        val out = mutableListOf<File>()
        base(context).walkTopDown().forEach { if (it.isFile) out += it }
        return out
    }
}
