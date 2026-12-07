package com.inktone.app.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/**
 * 视频素材仓库：和壁纸同一套「根目录 + 分类子目录」逻辑。
 *
 * 外部根目录（可在文件管理器里直接看到）：
 *   Android/data/com.inktone.app/files/墨音/动态/首页/    ← 首页竖屏背景
 *   Android/data/com.inktone.app/files/墨音/动态/横幅/    ← 抽屉横幅（横屏）
 */
object VideoRepository {

    private const val ROOT = "墨音"
    private const val BASE = "动态"

    enum class Kind(val folder: String) {
        HOME("首页"),
        BANNER("横幅")
    }

    fun dir(context: Context, kind: Kind): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "$ROOT/$BASE/${kind.folder}").apply { mkdirs() }
    }

    fun list(context: Context, kind: Kind): List<File> {
        val files = dir(context, kind).listFiles()?.filter { it.isFile } ?: emptyList()
        val ok = files.filter { it.extension.lowercase() in VIDEO_EXTS }
        return ok.sortedByDescending { it.lastModified() }
    }

    fun import(context: Context, uri: Uri, kind: Kind): String? = runCatching {
        val d = dir(context, kind)
        val display = queryName(context.contentResolver, uri) ?: "video.mp4"
        var ext = display.substringAfterLast('.', "").lowercase()
        if (ext !in VIDEO_EXTS) ext = "mp4"
        val baseName = display.substringBeforeLast('.').ifBlank { "video" }.take(24)
        val target = File(d, "$baseName-${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        target.absolutePath
    }.getOrNull()

    fun delete(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val f = File(path)
            f.exists() && f.delete()
        }.getOrDefault(false)
    }

    fun hintPath(context: Context, kind: Kind): String =
        dir(context, kind).absolutePath

    private fun queryName(resolver: ContentResolver, uri: Uri): String? =
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }

    private val VIDEO_EXTS = setOf("mp4", "mov", "mkv", "webm", "m4v", "3gp")
}
