package com.inktone.app.data

import android.content.Context

/** AI 相关的功能开关（与 Key 分开存，导出配置时会带上，但不会带 Key）。 */
object AiPrefs {

    private const val PREF = "inktone_ai_prefs"

    fun summaryEnabled(context: Context): Boolean =
        prefs(context).getBoolean("summary_enabled", true)

    fun setSummaryEnabled(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("summary_enabled", v).apply()

    /** 自动整理范围：0 关闭 / 1 每节 / 2 每章（默认）/ 3 每 3 章 / 4 整本 */
    fun cardScope(context: Context): Int =
        prefs(context).getInt("card_scope", 2)

    fun setCardScope(context: Context, v: Int) =
        prefs(context).edit().putInt("card_scope", v).apply()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
}
