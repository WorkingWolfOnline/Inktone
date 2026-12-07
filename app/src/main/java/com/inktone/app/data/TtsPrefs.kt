package com.inktone.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** 听书配置：引擎、火山凭证、语速。 */
object TtsPrefs {

    const val ENGINE_SYSTEM = 0
    const val ENGINE_VOLCANO = 1

    private const val FILE = "inktone_tts_secure"

    private fun prefs(context: Context): SharedPreferences = runCatching {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, FILE, key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse { context.getSharedPreferences(FILE + "_plain", Context.MODE_PRIVATE) }

    fun engine(context: Context): Int = prefs(context).getInt("engine", ENGINE_SYSTEM)
    fun setEngine(context: Context, v: Int) = prefs(context).edit().putInt("engine", v).apply()

    fun appId(context: Context): String = prefs(context).getString("app_id", "") ?: ""
    fun token(context: Context): String = prefs(context).getString("token", "") ?: ""
    fun speaker(context: Context): String = prefs(context).getString("speaker", "") ?: ""
    fun rate(context: Context): Float = prefs(context).getFloat("rate", 1.0f)

    fun save(context: Context, appId: String, token: String, speaker: String) {
        prefs(context).edit()
            .putString("app_id", appId.trim())
            .putString("token", token.trim())
            .putString("speaker", speaker.trim())
            .apply()
    }

    fun setRate(context: Context, v: Float) = prefs(context).edit().putFloat("rate", v).apply()

    fun volcanoReady(context: Context): Boolean =
        appId(context).isNotBlank() && token(context).isNotBlank() && speaker(context).isNotBlank()
}
