package com.momez.papugym.data.remote

import android.content.Context
import com.momez.papugym.BuildConfig

class ServerConfigStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBaseUrl(): String {
        val raw = prefs.getString(KEY_BASE_URL, null)?.trim().orEmpty()
        val effective = raw.ifBlank { BuildConfig.API_BASE_URL }
        return if (effective.endsWith("/")) effective else "$effective/"
    }

    fun getApiKey(): String {
        val raw = prefs.getString(KEY_API_KEY, null)?.trim().orEmpty()
        return raw.ifBlank { BuildConfig.API_KEY }
    }

    fun save(baseUrl: String, apiKey: String) {
        val normalizedUrl = baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        prefs.edit()
            .putString(KEY_BASE_URL, normalizedUrl)
            .putString(KEY_API_KEY, apiKey.trim())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "papu_gym_server_config"
        private const val KEY_BASE_URL = "api_base_url"
        private const val KEY_API_KEY = "api_key"
    }
}
