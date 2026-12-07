package com.inktone.app.data

import android.content.Context
import com.inktone.app.data.model.Book
import com.inktone.app.data.model.Card
import org.json.JSONArray
import org.json.JSONObject

/**
 * 读完就整理：按用户设置的范围，把刚读完的部分交给 AI 做成知识卡片。
 *
 * 范围（AiPrefs.cardScope）：
 *   0 关闭   1 每读完一节   2 每读完一章   3 每读完 3 章   4 整本书读完
 *
 * 没有 Key 或调用失败时，退化成一张「原文摘录卡」，不让这个功能变成死功能。
 */
object CardAutoService {

    private val running = mutableSetOf<String>()

    private fun posKey(bookId: String) = "card_pos_$bookId"

    fun lastPos(context: Context, bookId: String): Int =
        context.getSharedPreferences("inktone_card_pos", Context.MODE_PRIVATE)
            .getInt(posKey(bookId), -1)

    private fun setPos(context: Context, bookId: String, v: Int) =
        context.getSharedPreferences("inktone_card_pos", Context.MODE_PRIVATE)
            .edit().putInt(posKey(bookId), v).apply()

    /** 章节文本：从 startIndex 到 endIndex 的块拼起来 */
    fun textOf(doc: ReaderDocument, start: Int, end: Int): String =
        doc.blocks.mapIndexedNotNull { i, b ->
            if (doc.blockStarts[i] in start until end) b.text else null
        }.joinToString("\n")

    /**
     * 在阅读进度变化时调用。命中范围才触发，内部自行切线程。
     */
    fun onProgress(context: Context, book: Book, doc: ReaderDocument, progress: Float) {
        val scope = AiPrefs.cardScope(context)
        if (scope == 0) return
        if (book.id in running) return

        val total = doc.total.coerceAtLeast(1)
        if (doc.chapters.isEmpty()) return

        // 计算「单元」：按节 or 按章
        val units = if (scope == 1) {
            val sec = doc.chapters.filter { it.level >= 2 }
            if (sec.size >= 2) sec else doc.chapters.filter { it.level == 1 }.ifEmpty { doc.chapters }
        } else {
            doc.chapters.filter { it.level == 1 }.ifEmpty { doc.chapters }
        }
        if (units.size < 1) return

        val cutoff = (progress * total).toInt()
        var idx = units.indexOfLast { it.startIndex <= cutoff }
        if (idx < 0) return

        // 整本：只有接近读完才触发一次
        if (scope == 4) {
            if (progress < 0.99f || lastPos(context, book.id) >= 0) return
            setPos(context, book.id, 0)
            generate(context, book, doc, 0, doc.total, "全书")
            return
        }

        val last = lastPos(context, book.id)
        if (idx <= last) return

        // 每 3 章：只在跨过 3 的倍数时整理
        if (scope == 3 && (idx % 3) != 0) {
            setPos(context, book.id, idx)
            return
        }

        val from = (last + 1).coerceAtLeast(0)
        // 一次最多补 3 个单元，避免一次读太久后疯狂请求
        val to = minOf(idx, from + 3)
        val startChar = units[from].startIndex
        val endChar = if (to < units.size) units[to].startIndex else total
        val title = units[from].title

        setPos(context, book.id, to)
        generate(context, book, doc, startChar, endChar, title)
    }

    private fun generate(
        context: Context,
        book: Book,
        doc: ReaderDocument,
        start: Int,
        end: Int,
        chapterTitle: String
    ) {
        if (book.id in running) return
        running += book.id

        Thread {
            try {
                val body = textOf(doc, start, end).take(4000)
                if (body.isBlank()) return@Thread

                val providerId = AiKeyStore.currentProvider(context)
                val provider = AiProviders.byId(providerId)
                val key = AiKeyStore.apiKey(context, providerId)
                val model = AiKeyStore.currentModel(context, provider)

                val cards: List<Card> = if (key == null || !AiPrefs.summaryEnabled(context)) {
                    listOf(localExcerpt(book, chapterTitle, body))
                } else {
                    runCatching {
                        kotlinx.coroutines.runBlocking {
                            askAi(provider, key, model, book.title, chapterTitle, body)
                        }
                    }
                        .getOrElse { listOf(localExcerpt(book, chapterTitle, body)) }
                }

                cards.forEach { c ->
                    CardRepository.add(
                        context = context,
                        front = c.front,
                        back = c.back,
                        bookId = book.id,
                        bookTitle = book.title,
                        chapterTitle = chapterTitle,
                        tags = c.tags
                    )
                }
            } catch (_: Exception) {
                // 静默失败：整理失败不能影响阅读
            } finally {
                running -= book.id
            }
        }.start()
    }

    private fun localExcerpt(book: Book, chapterTitle: String, body: String): Card {
        val firstLine = body.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: chapterTitle
        return Card(
            id = "",
            front = chapterTitle.ifBlank { book.title },
            back = body.take(240).trim(),
            createdAt = 0L,
            tags = listOf("摘录")
        )
    }

    private suspend fun askAi(
        provider: AiProvider,
        key: String,
        model: String,
        bookTitle: String,
        chapterTitle: String,
        body: String
    ): List<Card> {
        val system = """
            你是读书助手。把给定章节整理成 3~6 张知识卡片，帮读者日后复习。
            只输出 JSON 数组，不要任何解释、不要代码块标记。格式：
            [{"front":"问题或概念（20字内）","back":"答案或解释（80字内）","tags":["学科/主题"]}]
            要求：front 是能唤起回忆的提问，back 是准确、具体、可独立理解的内容；不要编造原文没有的信息。
        """.trimIndent()

        val user = """
            书名：《$bookTitle》
            章节：$chapterTitle
            正文：
            $body
        """.trimIndent()

        val raw = AiClient.oneShot(provider, key, model, system, user, temperature = 0.3, maxTokens = 1500)
        val json = raw.substring(raw.indexOf('[').coerceAtLeast(0), (raw.lastIndexOf(']') + 1).coerceAtLeast(0))
        if (json.isBlank() || !json.startsWith("[")) return listOf(localExcerptByTitle(chapterTitle, body))

        val arr = JSONArray(json)
        val out = mutableListOf<Card>()
        for (i in 0 until minOf(arr.length(), 8)) {
            val o = arr.optJSONObject(i) ?: continue
            val front = o.optString("front").trim()
            val back = o.optString("back").trim()
            if (front.isBlank() || back.isBlank()) continue
            val tags = mutableListOf<String>()
            o.optJSONArray("tags")?.let { ta -> for (t in 0 until ta.length()) tags.add(ta.optString(t)) }
            out.add(Card("", front, back, 0L, tags = tags))
        }
        return out.ifEmpty { listOf(localExcerptByTitle(chapterTitle, body)) }
    }

    private fun localExcerptByTitle(chapterTitle: String, body: String): Card =
        Card("", chapterTitle.ifBlank { "摘录" }, body.take(240).trim(), 0L, tags = listOf("摘录"))
}
