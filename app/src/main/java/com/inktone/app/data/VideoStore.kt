package com.inktone.app.data

import android.content.Context
import java.io.File

object VideoStore {

    private const val PREF = "video_prefs"
    private const val KEY_HOME_STYLE = "home_style"
    private const val KEY_HOME_PATH = "home_path"
    private const val KEY_BANNER_PATH = "banner_path"
    private const val KEY_CARD_THEME = "card_theme"
    private const val KEY_LAST_STYLE = "last_builtin_style"

    /** 首页动态背景风格：内置三段 + 用户自定义 */
    enum class HomeStyle(val label: String) {
        DARK("水墨夜色"),
        LIGHT("宣纸晨光"),
        CUSTOM("自定义视频")
    }

    fun homeStyle(context: Context): HomeStyle {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_HOME_STYLE, HomeStyle.LIGHT.name) ?: HomeStyle.LIGHT.name
        return runCatching { HomeStyle.valueOf(raw) }.getOrDefault(HomeStyle.LIGHT)
    }

    fun setHomeStyle(context: Context, style: HomeStyle) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_HOME_STYLE, style.name).apply()

    fun homePath(context: Context): String? =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_HOME_PATH, null)

    fun setHomePath(context: Context, path: String?) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_HOME_PATH, path).apply()

    fun bannerPath(context: Context): String? =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_BANNER_PATH, null)

    fun setBannerPath(context: Context, path: String?) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_BANNER_PATH, path).apply()

    /** 卡片/按钮配色：0 跟随背景风格（默认） 1 强制浅色 2 强制深色 */
    fun cardTheme(context: Context): Int =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(KEY_CARD_THEME, 0)

    fun setCardTheme(context: Context, v: Int) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putInt(KEY_CARD_THEME, v).apply()

    /** 导入自定义视频前，上一次选中的内置风格（决定按钮配色） */
    fun lastBuiltInStyle(context: Context): HomeStyle {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_LAST_STYLE, HomeStyle.LIGHT.name) ?: HomeStyle.LIGHT.name
        return runCatching { HomeStyle.valueOf(raw) }
            .getOrDefault(HomeStyle.LIGHT)
            .let { if (it == HomeStyle.CUSTOM) HomeStyle.LIGHT else it }
    }

    fun setLastBuiltInStyle(context: Context, style: HomeStyle) {
        if (style == HomeStyle.CUSTOM) return
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_STYLE, style.name).apply()
    }
}
