package com.inktone.app.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 专注时长：按天记（今日），同时保留一个累计值。 */
object FocusStore {
    private const val PREF = "focus_prefs"
    private const val KEY_TOTAL = "total_seconds"
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

    private fun dayKey(): String = "day_" + fmt.format(Date())

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun add(context: Context, seconds: Int) {
        if (seconds <= 0) return
        val p = prefs(context)
        val today = p.getLong(dayKey(), 0L) + seconds
        val total = p.getLong(KEY_TOTAL, 0L) + seconds
        p.edit().putLong(dayKey(), today).putLong(KEY_TOTAL, total).apply()
    }

    /** 今天读了多少秒 */
    fun todaySeconds(context: Context): Long = prefs(context).getLong(dayKey(), 0L)

    /** 历史累计（旧数据兼容） */
    fun totalSeconds(context: Context): Long = prefs(context).getLong(KEY_TOTAL, 0L)
}
