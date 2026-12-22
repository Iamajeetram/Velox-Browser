package com.velox.browser

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.velox.browser.browser.BrowserTab
import com.velox.browser.browser.TabManager
import com.velox.browser.browser.WebViewConfigurator
import com.velox.browser.databinding.ActivityMainBinding
import com.velox.browser.downloader.DownloadService
import com.velox.browser.downloader.DownloadsActivity
import com.velox.browser.ui.BookmarksActivity
import com.velox.browser.ui.CustomizeActivity
import com.velox.browser.ui.DevToolsBottomSheet
import com.velox.browser.ui.HistoryActivity
import com.velox.browser.ui.TabsBottomSheet
import com.velox.browser.ui.ToolsBottomSheet

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val tabManager = TabManager()

    private val openUrlLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val url = result.data?.getStringExtra(BookmarksActivity.EXTRA_SELECTED_URL)
            if (!url.isNullOrBlank()) loadUrlInActiveTab(url)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Downloads proceed regardless */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        VeloxApp.onMemoryPressure = {
            runOnUiThread { tabManager.trimBackgroundTabs() }
        }

        requestNotificationPermissionIfNeeded()
        setupToolbarAndNavigation()
        setupHomeStartPage()
        setupBackPressHandler()

        val incomingUrl = intent?.dataString
        openNewTab(isIncognito = false, initialUrl = incomingUrl ?: VeloxApp.instance.prefs.homeUrl())
    }

    override fun onResume() {
        super.onResume()
        applyVisualCustomization()
        tabManager.activeTab?.let { tab ->
            tab.webView?.let { wv ->
                WebViewConfigurator.configure(wv, VeloxApp.instance.prefs, tab.isIncognito)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = intent.dataString
        if (!url.isNullOrBlank()) {
            openNewTab(isIncognito = false, initialUrl = url)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupHomeStartPage() {
        binding.editHomeSearch.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                val query = binding.editHomeSearch.text?.toString()?.trim().orEmpty()
                if (query.isNotEmpty()) {
                    binding.editHomeSearch.setText("")
                    loadUrlInActiveTab(normalizeInputToUrl(query))
                    hideKeyboard(binding.editHomeSearch)
                }
                true
            } else {
                false
            }
        }

        binding.dialGoogle.setOnClickListener { loadUrlInActiveTab("https://www.google.com") }
        binding.dialWiki.setOnClickListener { loadUrlInActiveTab("https://www.wikipedia.org") }
        binding.dialGithub.setOnClickListener { loadUrlInActiveTab("https://github.com") }
        binding.dialCustomize.setOnClickListener {
            startActivity(Intent(this, CustomizeActivity::class.java))
        }
    }

    private fun applyVisualCustomization() {
        val prefs = VeloxApp.instance.prefs
        val accent = prefs.accentColorInt()
        binding.progressBar.progressTintList = ColorStateList.valueOf(accent)
        binding.btnDevQuick.visibility = if (prefs.isDevModeEnabled) View.VISIBLE else View.GONE

        val wpFile = prefs.wallpaperFile()
        if (wpFile.exists() && wpFile.length() > 0) {
            val bmp = BitmapFactory.decodeFile(wpFile.absolutePath)
            binding.imgHomeWallpaper.setImageBitmap(bmp)
        } else {
            binding.imgHomeWallpaper.setImageResource(R.drawable.ic_launcher_background)
        }
    }

    private fun setupToolbarAndNavigation() {
        binding.editUrl.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                val input = binding.editUrl.text?.toString()?.trim().orEmpty()
                if (input.isNotEmpty()) {
                    loadUrlInActiveTab(normalizeInputToUrl(input))
                    hideKeyboard(binding.editUrl)
                }
                true
            } else {
                false
            }
        }

        // Direct 1-tap Private/Incognito Tab button in top bar
        binding.btnIncognitoDirect.setOnClickListener {
            openNewTab(isIncognito = true, initialUrl = BrowserTab.HOME_URL)
            Toast.makeText(this, "Private Tab opened", Toast.LENGTH_SHORT).show()
        }

        // Direct Developer Tools button (visible when Dev Mode is ON)
        binding.btnDevQuick.setOnClickListener {
            DevToolsBottomSheet(tabManager.activeTab, tabManager.activeTab?.webView)
                .show(supportFragmentManager, "devtools_sheet")
        }

        binding.btnRefresh.setOnClickListener {
            val tab = tabManager.activeTab ?: return@setOnClickListener
            if (tab.url == BrowserTab.HOME_URL) return@setOnClickListener
            val wv = tab.webView ?: return@setOnClickListener
            if (binding.progressBar.visibility == View.VISIBLE) {
                wv.stopLoading()
            } else {
                wv.reload()
            }
        }

        binding.btnBack.setOnClickListener {
            val wv = tabManager.activeTab?.webView
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
            } else if (tabManager.activeTab?.url != BrowserTab.HOME_URL) {
                showHomeStartPageForActiveTab()
            }
        }

        binding.btnForward.setOnClickListener {
            val wv = tabManager.activeTab?.webView
            if (wv != null && wv.canGoForward()) wv.goForward()
        }

        binding.btnHome.setOnClickListener {
            val home = VeloxApp.instance.prefs.homeUrl()
            if (home == BrowserTab.HOME_URL) {
                showHomeStartPageForActiveTab()
            } else {
                loadUrlInActiveTab(home)
            }
        }

        // Direct Download button right in bottom navigation bar
        binding.btnDownloadsDirect.setOnClickListener {
            startActivity(Intent(this, DownloadsActivity::class.java))
        }

        binding.btnTabs.setOnClickListener {
            TabsBottomSheet(
                tabs = tabManager.tabs,
                activeIndex = tabManager.activeIndex,
                onSelectTab = { idx -> switchToTab(idx) },
                onCloseTab = { idx ->
                    val next = tabManager.closeTab(idx)
                    if (next == null) {
                        openNewTab(false, VeloxApp.instance.prefs.homeUrl())
                    } else {
                        attachTabToContainer(next)
                    }
                    updateTabCountBadge()
                },
                onNewTab = { incognito ->
                    openNewTab(incognito, VeloxApp.instance.prefs.homeUrl())
                }
            ).show(supportFragmentManager, "tabs_sheet")
        }

        binding.btnMenu.setOnClickListener {
            val currentUrl = tabManager.activeTab?.url.orEmpty()
            val bookmarked = VeloxApp.instance.database.isBookmarked(currentUrl)
            ToolsBottomSheet(
                isBookmarked = bookmarked,
                onToggleBookmark = {
                    val tab = tabManager.activeTab ?: return@ToolsBottomSheet
                    if (tab.url == BrowserTab.HOME_URL) return@ToolsBottomSheet
                    val added = VeloxApp.instance.database.toggleBookmark(tab.title, tab.url)
                    Toast.makeText(
                        this,
                        if (added) "Bookmark saved" else "Bookmark removed",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onOpenBookmarks = {
                    openUrlLauncher.launch(Intent(this, BookmarksActivity::class.java))
                },
                onOpenHistory = {
                    openUrlLauncher.launch(Intent(this, HistoryActivity::class.java))
                },
                onOpenDownloads = {
                    startActivity(Intent(this, DownloadsActivity::class.java))
                },
                onOpenCustomize = {
                    startActivity(Intent(this, CustomizeActivity::class.java))
                },
                onOpenDevTools = {
                    DevToolsBottomSheet(tabManager.activeTab, tabManager.activeTab?.webView)
                        .show(supportFragmentManager, "devtools_sheet")
                },
                onFindInPage = {
                    binding.findBar.visibility = View.VISIBLE
                    binding.editFind.requestFocus()
                },
                onShare = {
                    val url = tabManager.activeTab?.url.orEmpty()
                    if (url.startsWith("http")) {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        startActivity(Intent.createChooser(share, "Share link"))
                    }
                },
                onSettingsChanged = { applySettingsToActiveTab() },
                onClearData = { clearBrowserData() }
            ).show(supportFragmentManager, "tools_sheet")
        }

        binding.btnFindNext.setOnClickListener {
            val query = binding.editFind.text?.toString().orEmpty()
            tabManager.activeTab?.webView?.findAllAsync(query)
            tabManager.activeTab?.webView?.findNext(true)
        }
        binding.btnFindClose.setOnClickListener {
            tabManager.activeTab?.webView?.clearMatches()
            binding.findBar.visibility = View.GONE
        }
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.findBar.visibility == View.VISIBLE) {
                    binding.findBar.visibility = View.GONE
                    tabManager.activeTab?.webView?.clearMatches()
                    return
                }
                val wv = tabManager.activeTab?.webView
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun openNewTab(isIncognito: Boolean, initialUrl: String) {
        val tab = BrowserTab(isIncognito = isIncognito, url = initialUrl)
        tab.webView = createWebViewForTab(tab)
        tabManager.addTab(tab)
        attachTabToContainer(tab)
        if (initialUrl != BrowserTab.HOME_URL) {
            tab.webView?.loadUrl(initialUrl)
        }
        updateTabCountBadge()
    }

    private fun switchToTab(index: Int) {
        val tab = tabManager.switchTo(index) ?: return
        if (tab.webView == null) {
            tab.webView = createWebViewForTab(tab)
            val saved = tab.savedState
            if (saved != null) {
                tab.webView?.restoreState(saved)
            } else if (tab.url.isNotBlank() && tab.url != BrowserTab.HOME_URL) {
                tab.webView?.loadUrl(tab.url)
            }
        }
        attachTabToContainer(tab)
    }

    private fun attachTabToContainer(tab: BrowserTab) {
        binding.webContainer.removeAllViews()
        val wv = tab.webView ?: return
        (wv.parent as? ViewGroup)?.removeView(wv)
        binding.webContainer.addView(
            wv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val isHome = tab.url == BrowserTab.HOME_URL
        binding.homeOverlay.visibility = if (isHome) View.VISIBLE else View.GONE
        binding.webContainer.visibility = if (isHome) View.GONE else View.VISIBLE
        binding.editUrl.setText(if (isHome) "" else tab.url)
        binding.txtHomeBadge.text = if (tab.isIncognito) "Velox Private Tab" else "Velox Browser"
        binding.topBar.setBackgroundColor(
            ContextCompat.getColor(
                this,
                if (tab.isIncognito) R.color.velox_incognito_bg else R.color.velox_surface
            )
        )
        updateNavButtons(wv)
    }

    private fun showHomeStartPageForActiveTab() {
        val tab = tabManager.activeTab ?: return
        tab.url = BrowserTab.HOME_URL
        tab.title = "New Tab"
        binding.homeOverlay.visibility = View.VISIBLE
        binding.webContainer.visibility = View.GONE
        binding.editUrl.setText("")
        binding.progressBar.visibility = View.GONE
    }

    private fun createWebViewForTab(tab: BrowserTab): WebView {
        val wv = WebView(this)
        WebViewConfigurator.configure(wv, VeloxApp.instance.prefs, tab.isIncognito)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString()
                if (VeloxApp.instance.prefs.isAdBlockEnabled &&
                    VeloxApp.instance.adBlockEngine.shouldBlock(url)
                ) {
                    return VeloxApp.instance.adBlockEngine.emptyResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                tab.url = url.orEmpty()
                if (tab == tabManager.activeTab) {
                    binding.homeOverlay.visibility = View.GONE
                    binding.webContainer.visibility = View.VISIBLE
                    binding.editUrl.setText(tab.url)
                    binding.progressBar.visibility = View.VISIBLE
                    updateNavButtons(view)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                tab.url = url.orEmpty()
                tab.title = view?.title?.ifBlank { tab.url } ?: tab.url
                if (!tab.isIncognito && tab.url.isNotBlank()) {
                    VeloxApp.instance.database.addHistory(tab.title, tab.url)
                }
                if (tab == tabManager.activeTab) {
                    binding.progressBar.visibility = View.GONE
                    updateNavButtons(view)
                }
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (tab == tabManager.activeTab) {
                    binding.progressBar.progress = newProgress
                    binding.progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                if (consoleMessage != null) {
                    val level = consoleMessage.messageLevel().name
                    tab.consoleLogs.add("[$level] ${consoleMessage.message()} (L${consoleMessage.lineNumber()})")
                    if (tab.consoleLogs.size > 150) {
                        tab.consoleLogs.removeAt(0)
                    }
                }
                return super.onConsoleMessage(consoleMessage)
            }
        }

        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            DownloadService.enqueueDownload(
                context = this,
                url = url,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType
            )
            Toast.makeText(this, "Fast download started", Toast.LENGTH_SHORT).show()
        }

        return wv
    }

    private fun loadUrlInActiveTab(url: String) {
        val tab = tabManager.activeTab ?: return
        tab.url = url
        if (url == BrowserTab.HOME_URL) {
            showHomeStartPageForActiveTab()
        } else {
            binding.homeOverlay.visibility = View.GONE
            binding.webContainer.visibility = View.VISIBLE
            tab.webView?.loadUrl(url)
        }
    }

    private fun normalizeInputToUrl(input: String): String {
        return when {
            input.startsWith("http://") || input.startsWith("https://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> VeloxApp.instance.prefs.buildSearchUrl(input)
        }
    }

    private fun applySettingsToActiveTab() {
        val prefs = VeloxApp.instance.prefs
        val desiredNight = if (prefs.isDarkMode) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        if (AppCompatDelegate.getDefaultNightMode() != desiredNight) {
            AppCompatDelegate.setDefaultNightMode(desiredNight)
        }
        applyVisualCustomization()
        tabManager.activeTab?.let { tab ->
            tab.webView?.let { wv ->
                WebViewConfigurator.configure(wv, prefs, tab.isIncognito)
                if (tab.url != BrowserTab.HOME_URL) wv.reload()
            }
        }
    }

    private fun clearBrowserData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        tabManager.activeTab?.webView?.clearCache(true)
        VeloxApp.instance.database.clearHistory()
        Toast.makeText(this, "Cache, cookies, and history cleared", Toast.LENGTH_SHORT).show()
    }

    private fun updateNavButtons(wv: WebView?) {
        binding.btnBack.alpha = if (wv?.canGoBack() == true) 1.0f else 0.4f
        binding.btnForward.alpha = if (wv?.canGoForward() == true) 1.0f else 0.4f
    }

    private fun updateTabCountBadge() {
        binding.txtTabCount.text = tabManager.tabs.size.toString()
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
        view.clearFocus()
    }

    override fun onDestroy() {
        VeloxApp.onMemoryPressure = null
        tabManager.destroyAll()
        super.onDestroy()
    }
}
