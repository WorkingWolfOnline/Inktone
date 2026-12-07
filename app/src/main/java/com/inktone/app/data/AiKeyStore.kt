package com.inktone.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * API Key 的本地存储：优先用 EncryptedSharedPreferences（Android Keystore），
 * 个别机型 Keystore 异常时退回普通 SharedPreferences，保证功能不崩。
 */
object AiKeyStore {

    private const val FILE_ENC = "inktone_ai_secure"
    private const val FILE_PLAIN = "inktone_ai_plain"
    private const val KEY_PROVIDER = "provider_id"
    private const val KEY_MODEL_PREFIX = "model_"

    private fun prefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                FILE_ENC,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences(FILE_PLAIN, Context.MODE_PRIVATE)
        }
    }

    fun apiKey(context: Context, providerId: String): String? =
        prefs(context).getString("key_$providerId", null)?.takeIf { it.isNotBlank() }

    fun setApiKey(context: Context, providerId: String, key: String?) {
        prefs(context).edit().apply {
            if (key.isNullOrBlank()) remove("key_$providerId") else putString("key_$providerId", key.trim())
        }.apply()
    }

    fun hasKey(context: Context, providerId: String): Boolean = apiKey(context, providerId) != null

    /** 当前选中的服务商 */
    fun currentProvider(context: Context): String =
        prefs(context).getString(KEY_PROVIDER, "deepseek") ?: "deepseek"

    fun setCurrentProvider(context: Context, id: String) {
        prefs(context).edit().putString(KEY_PROVIDER, id).apply()
    }

    /** 每个服务商记住上次选的模型 */
    fun model(context: Context, providerId: String): String? =
        prefs(context).getString(KEY_MODEL_PREFIX + providerId, null)

    fun setModel(context: Context, providerId: String, model: String) {
        prefs(context).edit().putString(KEY_MODEL_PREFIX + providerId, model).apply()
    }

    fun currentModel(context: Context, provider: AiProvider): String =
        model(context, provider.id) ?: provider.defaultModel
}
