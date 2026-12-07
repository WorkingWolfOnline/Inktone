package com.inktone.app.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 导出全部：设置、记忆（人格卡/逐日/日记/收藏/账本）、听墨会话、知识卡片、阅读进度。
 * 不含 API Key。
 */
object ExportService {

    fun export(context: Context): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "墨音/导出").apply { mkdirs() }
        val zip = File(dir, "墨音-导出-$stamp.zip")

        ZipOutputStream(zip.outputStream().buffered()).use { zos ->
            fun put(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }

            fun putFile(name: String, file: File) {
                if (file.isFile) put(name, file.readBytes())
            }

            // 设置（脱敏）
            val settings = buildString {
                append("{\n")
                append("  \"version\": \"${appVersion(context)}\",\n")
                append("  \"aiSummary\": ${AiPrefs.summaryEnabled(context)},\n")
                append("  \"cardScope\": ${AiPrefs.cardScope(context)},\n")
                append("  \"provider\": \"${AiKeyStore.currentProvider(context)}\",\n")
                append("  \"homeStyle\": \"${VideoStore.homeStyle(context)}\",\n")
                append("  \"cardTheme\": ${VideoStore.cardTheme(context)},\n")
                append("  \"note\": \"不包含任何 API Key\"\n")
                append("}\n")
            }
            put("设置/settings.json", settings.toByteArray())

            // 记忆
            MemoryStore.allFiles(context).forEach { f ->
                val rel = f.absolutePath.substringAfter("墨音/记忆/", f.name)
                putFile("记忆/$rel", f)
            }

            // 会话
            val sessionDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "墨音/听墨/会话")
            sessionDir.listFiles()?.forEach { putFile("听墨/会话/${it.name}", it) }

            // 卡片
            putFile("卡片/cards.json", File(context.filesDir, "cards.json"))

            // 书（换手机也能把书带走）
            File(context.filesDir, "books").listFiles()?.forEach {
                if (it.isFile) putFile("书籍/${it.name}", it)
            }
            putFile("阅读/books_index.json", File(context.filesDir, "books_index.json"))

            put(
                "README.txt",
                """
                墨音 Inktone 导出
                导出时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())}

                里面有什么：
                  设置/          偏好（不含 Key）
                  记忆/persona.md 她的人格卡
                  记忆/逐日/     和她的原话记录
                  记忆/日记/     她自己写的日子
                  记忆/收藏/     她喜欢的句子
                  记忆/账本.md   承诺与事实
                  听墨/会话/     聊天记录
                  卡片/          知识卡片
                  阅读/          书架与阅读进度

                换手机：把这份 zip 存好；回到 App 后可在文件管理里直接查看，
                记忆文件是纯 Markdown，用任何文本编辑器都能打开。
                """.trimIndent().toByteArray()
            )
        }
        return zip
    }

    private fun appVersion(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"
}
