package com.inktone.app.data

import android.content.Context
import com.inktone.app.R
import java.io.File

object CompassMod {

    private const val ROOT = "墨音"
    private const val DIAL_DIR = "表盘"
    private const val NEEDLE_DIR = "指针"
    private val imageExts = setOf("png", "jpg", "jpeg", "webp")

    private const val PREF = "compass_prefs"
    private const val KEY_VERSION = "default_version"
    private const val DEFAULT_VERSION = 2

    private fun root(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, ROOT)

    fun dialDir(context: Context): File = File(root(context), DIAL_DIR)
    fun needleDir(context: Context): File = File(root(context), NEEDLE_DIR)

    /** 创建表盘/指针文件夹，并把默认资源复制进去；升级时替换旧默认模组（不动用户自建文件） */
    fun ensureDefaults(context: Context) {
        val dd = dialDir(context).apply { mkdirs() }
        val nd = needleDir(context).apply { mkdirs() }
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        if (prefs.getInt(KEY_VERSION, 1) < DEFAULT_VERSION) {
            dd.listFiles { f -> f.isFile && f.name.startsWith("默认表盘") }?.forEach { it.delete() }
            nd.listFiles { f -> f.isFile && f.name.startsWith("默认指针") }?.forEach { it.delete() }
            prefs.edit().putInt(KEY_VERSION, DEFAULT_VERSION).apply()
        }

        if (dd.listFiles().isNullOrEmpty()) {
            copyResource(context, R.drawable.compass_dial, File(dd, "默认表盘.webp"))
        }
        if (nd.listFiles().isNullOrEmpty()) {
            copyResource(context, R.drawable.compass_needle, File(nd, "默认指针.webp"))
        }
    }

    /** 表盘文件夹里第一张图片 */
    fun dialFile(context: Context): File? = firstImage(dialDir(context))

    /** 指针文件夹里第一张图片 */
    fun needleFile(context: Context): File? = firstImage(needleDir(context))

    private fun firstImage(dir: File): File? =
        dir.listFiles()?.firstOrNull { it.isFile && it.extension.lowercase() in imageExts }

    private fun copyResource(context: Context, resId: Int, target: File) {
        try {
            context.resources.openRawResource(resId).use { ins ->
                target.outputStream().use { out -> ins.copyTo(out) }
            }
        } catch (e: Exception) {
            // 忽略复制失败
        }
    }
}
