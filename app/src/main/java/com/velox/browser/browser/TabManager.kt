package com.velox.browser.browser

import android.os.Bundle

class TabManager {

    private val _tabs = mutableListOf<BrowserTab>()
    val tabs: List<BrowserTab> get() = _tabs

    var activeIndex: Int = -1
        private set

    val activeTab: BrowserTab?
        get() = _tabs.getOrNull(activeIndex)

    fun addTab(tab: BrowserTab): BrowserTab {
        pauseInactiveTabs()
        _tabs.add(tab)
        activeIndex = _tabs.lastIndex
        return tab
    }

    fun switchTo(index: Int): BrowserTab? {
        if (index !in _tabs.indices) return null
        if (index == activeIndex) return activeTab
        pauseInactiveTabs()
        activeIndex = index
        val target = _tabs[index]
        target.webView?.onResume()
        return target
    }

    fun closeTab(index: Int): BrowserTab? {
        if (index !in _tabs.indices) return null
        val removed = _tabs.removeAt(index)
        removed.webView?.apply {
            stopLoading()
            onPause()
            destroy()
        }
        removed.webView = null
        activeIndex = when {
            _tabs.isEmpty() -> -1
            index <= activeIndex -> (activeIndex - 1).coerceAtLeast(0)
            else -> activeIndex
        }
        activeTab?.webView?.onResume()
        return activeTab
    }

    fun pauseInactiveTabs() {
        _tabs.forEachIndexed { idx, tab ->
            if (idx != activeIndex) {
                tab.webView?.onPause()
            }
        }
    }

    fun trimBackgroundTabs() {
        _tabs.forEachIndexed { idx, tab ->
            if (idx != activeIndex && tab.webView != null) {
                val bundle = Bundle()
                tab.webView?.saveState(bundle)
                tab.savedState = bundle
                tab.webView?.stopLoading()
                tab.webView?.onPause()
                tab.webView?.destroy()
                tab.webView = null
            }
        }
    }

    fun destroyAll() {
        _tabs.forEach { tab ->
            tab.webView?.apply {
                stopLoading()
                onPause()
                destroy()
            }
            tab.webView = null
        }
        _tabs.clear()
        activeIndex = -1
    }
}
