package com.inktone.app.data.model

/** 一张知识卡片。source* 字段记录它从哪本书哪一章来。 */
data class Card(
    val id: String,
    val front: String,
    val back: String,
    val createdAt: Long,
    val bookId: String = "",
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val tags: List<String> = emptyList()
)
