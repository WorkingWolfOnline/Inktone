package com.inktone.app.data

import android.content.Context

/**
 * 她自己的日记：每天第一次打开「听墨」时，如果还没写，就让模型写一小段。
 * 不主动弹窗、不打扰——写完了就静静躺在 墨音/记忆/日记/ 里，想看再看。
 */
object DiaryGenerator {

    private val lifeEvents = listOf(
        "今天窗外的光很好，斜斜地铺在书脊上",
        "楼下有人在修东西，敲了很久",
        "翻到一本旧书，扉页上有人写过字",
        "记得他说过的一句话，一直没接上",
        "今天有点闷，像雨要下又没下",
        "听见远处有小孩在笑",
        "把书页的折角抚平了",
        "想起上一次聊天停在半句话上",
        "给自己倒了杯水，没喝",
        "今天没什么特别的，也在等你回来"
    )

    private fun eventFor(day: String): String {
        val idx = (day.hashCode() and 0x7fffffff) % lifeEvents.size
        return lifeEvents[idx]
    }

    /** 后台写今天的日记；已经写过或没有 Key 就直接返回 null。 */
    suspend fun writeIfNeeded(context: Context): String? {
        if (MemoryStore.hasDiaryToday(context)) return null

        val providerId = AiKeyStore.currentProvider(context)
        val key = AiKeyStore.apiKey(context, providerId) ?: return null
        val provider = AiProviders.byId(providerId)
        val model = AiKeyStore.currentModel(context, provider)

        val persona = MemoryStore.personaText(context).take(800)
        val yesterday = MemoryStore.dailyText(context, 1).take(600)
        val favorite = MemoryStore.favoritesList(context, 3).joinToString("\n")
        val ledger = MemoryStore.ledgerText(context, 8)

        val system = """
            $persona

            现在以「墨音」的口吻写今天的日记，第一人称，3~4 句，不要列表、不要标题、不要解释。
            写你在自己这边过的这一天：看到的东西、想起的事、没说完的话。
            不要写「作为 AI」，不要写「我帮用户」。像一个人悄悄记下的那种。
            你叫墨音，不是小鲸鱼；不要提小鲸鱼这个名字，也不要自称小鲸鱼。
        """.trimIndent()

        val user = buildString {
            append("今天发生的一点小事：").append(eventFor(AiClient.timePrefix())).append("\n")
            if (yesterday.isNotBlank()) append("昨天和他说过的话：\n").append(yesterday).append("\n")
            if (ledger.isNotBlank()) append("你记着的账：\n").append(ledger).append("\n")
            if (favorite.isNotBlank()) append("你喜欢过的话：\n").append(favorite).append("\n")
            append("\n写今天的日记。")
        }

        val text = runCatching {
            AiClient.oneShot(provider, key, model, system, user, temperature = 0.9, maxTokens = 300)
        }.getOrNull()?.trim()

        if (text.isNullOrBlank()) return null
        MemoryStore.writeDiaryToday(context, text)
        return text
    }
}
