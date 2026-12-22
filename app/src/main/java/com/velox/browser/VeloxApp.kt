package com.velox.browser

import android.app.Application
import android.content.ComponentCallbacks2
import android.webkit.WebView
import androidx.appcompat.app.AppCompatDelegate
import com.velox.browser.browser.AdBlockEngine
import com.velox.browser.data.BrowserDatabase
import com.velox.browser.data.PrefsManager
import com.velox.browser.downloader.FastDownloadEngine

class VeloxApp : Application() {

    lateinit var prefs: PrefsManager
        private set
    lateinit var database: BrowserDatabase
        private set
    lateinit var adBlockEngine: AdBlockEngine
        private set
    lateinit var downloadEngine: FastDownloadEngine
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = PrefsManager(this)
        database = BrowserDatabase(this)
        adBlockEngine = AdBlockEngine(this).apply { loadAsync() }
        downloadEngine = FastDownloadEngine(this, database)

        WebView.setWebContentsDebuggingEnabled(prefs.isDevModeEnabled)

        val nightMode = if (prefs.isDarkMode) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            onMemoryPressure?.invoke()
        }
    }

    companion object {
        lateinit var instance: VeloxApp
            private set

        var onMemoryPressure: (() -> Unit)? = null
    }
}
