package com.velox.browser.browser

import android.os.Bundle
import android.webkit.WebView
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val isIncognito: Boolean = false,
    var title: String = "New Tab",
    var url: String = HOME_URL,
    var webView: WebView? = null,
    var savedState: Bundle? = null,
    val consoleLogs: MutableList<String> = mutableListOf()
) {
    companion object {
        const val HOME_URL = "velox://home"
    }
}
