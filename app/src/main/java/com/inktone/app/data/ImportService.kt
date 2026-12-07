package com.inktone.app.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipFile

/**
 * 导入备份（纯本地版）：恢复书、书架索引、知识卡片。
 * 策略：恢复优先、已有不覆盖——刚重装的空 App 会被完整填回。
 */
object ImportService {

    data class Result(
        val books: Int,
        val cards: Int,
        val skipped: Int
    ) {
        fun summary(): String = buildString {
            if (books > 0) append("书 $books 本，")
            if (cards > 0) append("卡片 $cards 张，")
            if (books == 0 && cards == 0) append("没有发现可恢复的内容，")
            append("跳过已存在 $skipped 个")
        }
    }

    fun import(context: Context, uri: Uri): Result {
        val tmp = File(context.cacheDir, "import_${System.currentTimeMillis()}.zip")
        context.contentResolver.openInputStream(uri)?.use { ins ->
            tmp.outputStream().use { outs -> ins.copyTo(outs) }
        } ?: error("读不到这个文件")

        var books = 0
        var cards = 0
        var skipped = 0

        ZipFile(tmp).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                val name = entry.name
                val bytes = zip.getInputStream(entry).use { it.readBytes() }

                when {
                    name == "阅读/books_index.json" -> {
                        val local = File(context.filesDir, "books_index.json")
                        if (!local.exists() || local.length() < 5L) {
                            local.writeBytes(bytes)
                            books = countArray(bytes)
                        } else skipped++
                    }

                    name.startsWith("书籍/") -> {
                        val dir = File(context.filesDir, "books").apply { mkdirs() }
                        val target = File(dir, name.removePrefix("书籍/"))
                        if (target.exists()) skipped++ else target.writeBytes(bytes)
                    }

                    name == "卡片/cards.json" -> {
                        val local = File(context.filesDir, "cards.json")
                        if (!local.exists() || local.length() < 5L) {
                            local.writeBytes(bytes)
                            cards = countArray(bytes)
                        } else skipped++
                    }

                    else -> skipped++
                }
            }
        }
        tmp.delete()
        return Result(books, cards, skipped)
    }

    private fun countArray(bytes: ByteArray): Int = runCatching {
        org.json.JSONArray(String(bytes, Charsets.UTF_8)).length()
    }.getOrDefault(0)
}
