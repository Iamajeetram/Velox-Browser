package com.velox.browser.browser

import android.annotation.SuppressLint
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.velox.browser.data.PrefsManager

object WebViewConfigurator {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView, prefs: PrefsManager, isIncognito: Boolean) {
        WebView.setWebContentsDebuggingEnabled(prefs.isDevModeEnabled)
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        webView.settings.apply {
            javaScriptEnabled = prefs.isJavaScriptEnabled
            domStorageEnabled = !isIncognito
            databaseEnabled = !isIncognito
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            textZoom = prefs.textZoomPercent
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (isIncognito) {
                WebSettings.LOAD_NO_CACHE
            } else {
                WebSettings.LOAD_DEFAULT
            }
            loadsImagesAutomatically = !prefs.isLiteMode
            blockNetworkImage = prefs.isLiteMode
            userAgentString = when {
                prefs.customUserAgent.isNotBlank() -> prefs.customUserAgent
                prefs.isDesktopMode -> DESKTOP_USER_AGENT
                else -> WebSettings.getDefaultUserAgent(webView.context)
            }
        }

        CookieManager.getInstance().setAcceptCookie(!isIncognito)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, prefs.isDarkMode)
        }
    }
}
