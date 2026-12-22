package com.velox.browser.data

import android.content.Context
import android.graphics.Color
import com.velox.browser.browser.BrowserTab
import java.io.File

class PrefsManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("velox_prefs", Context.MODE_PRIVATE)

    var isAdBlockEnabled: Boolean
        get() = prefs.getBoolean("ad_block", true)
        set(value) = prefs.edit().putBoolean("ad_block", value).apply()

    var isLiteMode: Boolean
        get() = prefs.getBoolean("lite_mode", false)
        set(value) = prefs.edit().putBoolean("lite_mode", value).apply()

    var isDesktopMode: Boolean
        get() = prefs.getBoolean("desktop_mode", false)
        set(value) = prefs.edit().putBoolean("desktop_mode", value).apply()

    var isDarkMode: Boolean
        get() = prefs.getBoolean("dark_mode", false)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var isDevModeEnabled: Boolean
        get() = prefs.getBoolean("dev_mode", false)
        set(value) = prefs.edit().putBoolean("dev_mode", value).apply()

    var isJavaScriptEnabled: Boolean
        get() = prefs.getBoolean("js_enabled", true)
        set(value) = prefs.edit().putBoolean("js_enabled", value).apply()

    var textZoomPercent: Int
        get() = prefs.getInt("text_zoom", 100).coerceIn(75, 150)
        set(value) = prefs.edit().putInt("text_zoom", value.coerceIn(75, 150)).apply()

    var accentColorHex: String
        get() = prefs.getString("accent_color", "#1A73E8") ?: "#1A73E8"
        set(value) = prefs.edit().putString("accent_color", value).apply()

    fun accentColorInt(): Int = runCatching { Color.parseColor(accentColorHex) }.getOrDefault(0xFF1A73E8.toInt())

    var customUserAgent: String
        get() = prefs.getString("custom_ua", "") ?: ""
        set(value) = prefs.edit().putString("custom_ua", value.trim()).apply()

    var customHomepage: String
        get() = prefs.getString("custom_home", "") ?: ""
        set(value) = prefs.edit().putString("custom_home", value.trim()).apply()

    var searchEngine: String
        get() = prefs.getString("search_engine", "google") ?: "google"
        set(value) = prefs.edit().putString("search_engine", value).apply()

    var downloadThreads: Int
        get() = prefs.getInt("download_threads", 4).coerceIn(1, 8)
        set(value) = prefs.edit().putInt("download_threads", value.coerceIn(1, 8)).apply()

    fun wallpaperFile(): File = File(context.filesDir, "tab_wallpaper.jpg")

    fun hasCustomWallpaper(): Boolean = wallpaperFile().exists() && wallpaperFile().length() > 0

    fun homeUrl(): String {
        val custom = customHomepage
        return if (custom.isNotBlank()) custom else BrowserTab.HOME_URL
    }

    fun buildSearchUrl(query: String): String {
        val encoded = android.net.Uri.encode(query)
        return when (searchEngine) {
            "duckduckgo" -> "https://duckduckgo.com/?q=$encoded"
            "bing" -> "https://www.bing.com/search?q=$encoded"
            "brave" -> "https://search.brave.com/search?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }
}
