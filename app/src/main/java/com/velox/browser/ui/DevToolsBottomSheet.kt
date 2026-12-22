package com.velox.browser.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.velox.browser.browser.BrowserTab
import com.velox.browser.databinding.BottomSheetDevtoolsBinding

class DevToolsBottomSheet(
    private val tab: BrowserTab?,
    private val webView: WebView?
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetDevtoolsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = BottomSheetDevtoolsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        refreshConsole()

        binding.btnRunJs.setOnClickListener {
            val script = binding.editJsInput.text?.toString()?.trim().orEmpty()
            if (script.isEmpty() || webView == null) return@setOnClickListener
            tab?.consoleLogs?.add("> $script")
            webView.evaluateJavascript(script) { result ->
                tab?.consoleLogs?.add("< $result")
                refreshConsole()
            }
        }

        binding.btnViewSource.setOnClickListener {
            if (webView == null) return@setOnClickListener
            webView.evaluateJavascript("document.documentElement.outerHTML") { html ->
                val cleaned = html
                    ?.removePrefix("\"")
                    ?.removeSuffix("\"")
                    ?.replace("\\u003C", "<")
                    ?.replace("\\n", "\n")
                    ?.replace("\\\"", "\"")
                    .orEmpty()
                binding.txtDevOutput.text = cleaned.take(12_000).ifBlank { "(Empty page)" }
            }
        }

        binding.btnInspectInfo.setOnClickListener {
            val url = tab?.url.orEmpty()
            val ua = webView?.settings?.userAgentString.orEmpty()
            val cookies = if (url.startsWith("http")) CookieManager.getInstance().getCookie(url).orEmpty() else "(none)"
            binding.txtDevOutput.text = buildString {
                appendLine("URL: $url")
                appendLine("Incognito: ${tab?.isIncognito}")
                appendLine("User-Agent: $ua")
                appendLine("Cookies: ${cookies.ifBlank { "(none)" }}")
            }
        }

        binding.btnClearConsole.setOnClickListener {
            tab?.consoleLogs?.clear()
            refreshConsole()
        }
    }

    private fun refreshConsole() {
        val logs = tab?.consoleLogs.orEmpty()
        binding.txtDevOutput.text = if (logs.isEmpty()) {
            "Console ready. Run JS or tap View HTML Source / Page Info."
        } else {
            logs.takeLast(60).joinToString("\n")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
