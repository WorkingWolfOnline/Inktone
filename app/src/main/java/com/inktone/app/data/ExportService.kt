package com.inktone.app.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 导出全部（纯本地版）：设置、书、阅读进度、知识卡片。
 * 不含任何网络/AI 相关内容。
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

            val settings = buildString {
                append("{\n")
                append("  \"version\": \"${appVersion(context)}\",\n")
                append("  \"theme\": ${ThemeStore.index(context)},\n")
                append("  \"darkMode\": ${ThemeStore.darkMode(context)},\n")
                append("  \"homeStyle\": \"${VideoStore.homeStyle(context)}\",\n")
                append("  \"focusToday\": ${FocusStore.todaySeconds(context)}\n")
                append("}\n")
            }
            put("设置/settings.json", settings.toByteArray())

            putFile("阅读/books_index.json", File(context.filesDir, "books_index.json"))
            File(context.filesDir, "books").listFiles()?.forEach {
                if (it.isFile) putFile("书籍/${it.name}", it)
            }
            putFile("卡片/cards.json", File(context.filesDir, "cards.json"))

            put(
                "README.txt",
                """
                墨音 Inktone 导出（纯本地版）
                导出时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())}

                里面有什么：
                  设置/          主题、深色模式、首页风格
                  阅读/          书架索引与阅读进度
                  书籍/          书本身
                  卡片/          知识卡片

                重装或换手机后，用「导入备份」选这个 zip 就能找回。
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
