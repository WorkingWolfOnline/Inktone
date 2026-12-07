package com.inktone.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 「正在读的这本书 / 这一章 / 这一节 / 这一段」。
 * 阅读页更新它，听墨读它——用于书内讨论和「读第三章给我听」。
 */
object ReadingContextStore {

    var bookId by mutableStateOf("")
    var bookTitle by mutableStateOf("")
    var chapterTitle by mutableStateOf("")
    var sectionTitle by mutableStateOf("")
    var paragraphIndex by mutableStateOf(0)
    var text by mutableStateOf("")

    fun hasContext(): Boolean = text.isNotBlank()

    fun set(book: com.inktone.app.data.model.Book, chapter: String, section: String, para: Int, body: String) {
        bookId = book.id
        bookTitle = book.title
        chapterTitle = chapter
        sectionTitle = section
        paragraphIndex = para
        text = body
    }

    fun clear() {
        bookId = ""
        bookTitle = ""
        chapterTitle = ""
        sectionTitle = ""
        paragraphIndex = 0
        text = ""
    }

    fun label(): String = buildString {
        if (bookTitle.isNotBlank()) append("《").append(bookTitle).append("》")
        if (chapterTitle.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(chapterTitle)
        }
        if (sectionTitle.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(sectionTitle)
        }
        if (paragraphIndex > 0) {
            if (isNotEmpty()) append(" · ")
            append("第 ").append(paragraphIndex).append(" 段")
        }
    }
}
