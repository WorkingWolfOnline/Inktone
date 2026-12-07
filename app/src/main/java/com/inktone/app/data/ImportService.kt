package com.inktone.app.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipFile

/**
 * 导入备份：读回导出的 zip。
 * 策略是「恢复优先、已有不覆盖」——刚重装的空 App 会被完整填回；
 * 平时导入不会覆盖你现在正在用的记忆。
 */
object ImportService {

    data class Result(
        val memoryFiles: Int,
        val sessionFiles: Int,
        val cards: Int,
        val books: Int,
        val skipped: Int
    ) {
        fun summary(): String = buildString {
            append("记忆 $memoryFiles 个文件")
            if (sessionFiles > 0) append("，会话 $sessionFiles 个")
            if (cards > 0) append("，卡片 $cards 张")
            if (books > 0) append("，书 $books 本")
            if (skipped > 0) append("，跳过已存在 $skipped 个")
        }
    }

    fun import(context: Context, uri: Uri): Result {
        val tmp = File(context.cacheDir, "import_${System.currentTimeMillis()}.zip")
        context.contentResolver.openInputStream(uri)?.use { ins ->
            tmp.outputStream().use { outs -> ins.copyTo(outs) }
        } ?: error("读不到这个文件")

        var memory = 0
        var sessions = 0
        var cards = 0
        var books = 0
        var skipped = 0

        val memRoot = MemoryStore.root(context)
        val sessionDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "墨音/听墨/会话").apply { mkdirs() }

        ZipFile(tmp).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                val name = entry.name
                val bytes = zip.getInputStream(entry).use { it.readBytes() }

                when {
                    name.startsWith("记忆/") -> {
                        val target = File(memRoot, name.removePrefix("记忆/"))
                        target.parentFile?.mkdirs()
                        if (target.exists()) skipped++ else { target.writeBytes(bytes); memory++ }
                    }

                    name.startsWith("听墨/会话/") -> {
                        val target = File(sessionDir, name.removePrefix("听墨/会话/"))
                        if (target.exists()) skipped++ else { target.writeBytes(bytes); sessions++ }
                    }

                    name == "卡片/cards.json" -> {
                        val local = File(context.filesDir, "cards.json")
                        if (!local.exists() || local.length() < 5L) {
                            local.writeBytes(bytes)
                            cards = countCards(bytes)
                        } else skipped++
                    }

                    name == "阅读/books_index.json" -> {
                        val local = File(context.filesDir, "books_index.json")
                        if (!local.exists() || local.length() < 5L) {
                            local.writeBytes(bytes)
                            books = countBooks(bytes)
                        } else skipped++
                    }

                    name.startsWith("书籍/") -> {
                        val dir = File(context.filesDir, "books").apply { mkdirs() }
                        val target = File(dir, name.removePrefix("书籍/"))
                        if (target.exists()) skipped++ else target.writeBytes(bytes)
                    }

                    else -> skipped++
                }
            }
        }
        tmp.delete()
        return Result(memory, sessions, cards, books, skipped)
    }

    private fun countCards(bytes: ByteArray): Int = runCatching {
        org.json.JSONArray(String(bytes, Charsets.UTF_8)).length()
    }.getOrDefault(0)

    private fun countBooks(bytes: ByteArray): Int = runCatching {
        org.json.JSONArray(String(bytes, Charsets.UTF_8)).length()
    }.getOrDefault(0)
}
