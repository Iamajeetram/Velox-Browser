package com.velox.browser.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

class AdBlockEngine(private val context: Context) {

    @Volatile
    private var blockedHosts: Set<String> = emptySet()

    val blockedCount = AtomicInteger(0)

    fun loadAsync() {
        CoroutineScope(Dispatchers.IO).launch {
            val hosts = HashSet<String>(512)
            try {
                context.assets.open("adblock_hosts.txt").bufferedReader().useLines { lines ->
                    lines.forEach { raw ->
                        val line = raw.trim().lowercase()
                        if (line.isNotEmpty() && !line.startsWith("#")) {
                            hosts.add(line)
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep empty set if asset cannot be read
            }
            blockedHosts = hosts
        }
    }

    fun shouldBlock(url: String?): Boolean {
        if (url.isNullOrBlank() || blockedHosts.isEmpty()) return false
        val host = Uri.parse(url).host?.lowercase() ?: return false
        var candidate = host
        while (candidate.contains(".")) {
            if (blockedHosts.contains(candidate)) {
                blockedCount.incrementAndGet()
                return true
            }
            val dotIndex = candidate.indexOf('.')
            if (dotIndex == -1 || dotIndex == candidate.lastIndex) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            ByteArrayInputStream(ByteArray(0))
        )
    }
}
