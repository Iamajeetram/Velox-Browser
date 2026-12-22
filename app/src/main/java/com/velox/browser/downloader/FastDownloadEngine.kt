package com.velox.browser.downloader

import android.content.Context
import android.os.Environment
import android.webkit.URLUtil
import com.velox.browser.data.BrowserDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class FastDownloadEngine(
    private val context: Context,
    private val database: BrowserDatabase
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow<List<DownloadItem>>(database.getDownloads())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    fun enqueue(
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        threads: Int = 4
    ): DownloadItem {
        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .ifBlank { "download_${System.currentTimeMillis()}" }
        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads").apply { mkdirs() }
        val outputFile = uniqueFile(targetDir, guessedName)

        val item = DownloadItem(
            fileName = outputFile.name,
            url = url,
            filePath = outputFile.absolutePath,
            status = DownloadStatus.QUEUED
        )
        saveAndPublish(item)
        startDownload(item, userAgent, threads.coerceIn(1, 8))
        return item
    }

    fun pause(id: String) {
        activeJobs.remove(id)?.cancel()
        val current = _downloads.value.firstOrNull { it.id == id } ?: return
        if (current.status == DownloadStatus.DOWNLOADING || current.status == DownloadStatus.QUEUED) {
            saveAndPublish(current.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0))
        }
    }

    fun resume(id: String, threads: Int = 4) {
        val current = _downloads.value.firstOrNull { it.id == id } ?: return
        if (current.status == DownloadStatus.PAUSED || current.status == DownloadStatus.FAILED) {
            startDownload(current.copy(status = DownloadStatus.QUEUED), null, threads)
        }
    }

    fun cancelAndDelete(id: String) {
        activeJobs.remove(id)?.cancel()
        val current = _downloads.value.firstOrNull { it.id == id }
        if (current != null) {
            runCatching { File(current.filePath).delete() }
        }
        database.deleteDownload(id)
        _downloads.value = _downloads.value.filterNot { it.id == id }
    }

    private fun startDownload(initial: DownloadItem, userAgent: String?, threads: Int) {
        activeJobs[initial.id]?.cancel()
        val job = scope.launch {
            var current = initial.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null)
            saveAndPublish(current)
            try {
                val probe = probeServer(current.url, userAgent)
                val totalSize = probe.contentLength
                current = current.copy(totalBytes = totalSize)
                saveAndPublish(current)

                val outFile = File(current.filePath)
                outFile.parentFile?.mkdirs()

                if (probe.acceptsRanges && totalSize > 512 * 1024 && threads > 1) {
                    downloadSegmented(current, outFile, totalSize, threads, userAgent)
                } else {
                    downloadSingleStream(current, outFile, totalSize, userAgent)
                }

                val done = _downloads.value.firstOrNull { it.id == current.id } ?: current
                saveAndPublish(
                    done.copy(
                        downloadedBytes = if (totalSize > 0) totalSize else outFile.length(),
                        totalBytes = if (totalSize > 0) totalSize else outFile.length(),
                        speedBytesPerSec = 0,
                        status = DownloadStatus.COMPLETED
                    )
                )
            } catch (_: CancellationException) {
                // Handled by pause() or cancelAndDelete()
            } catch (e: Exception) {
                val failed = _downloads.value.firstOrNull { it.id == current.id } ?: current
                saveAndPublish(
                    failed.copy(
                        status = DownloadStatus.FAILED,
                        speedBytesPerSec = 0,
                        errorMessage = e.message ?: "Download failed"
                    )
                )
            } finally {
                activeJobs.remove(initial.id)
            }
        }
        activeJobs[initial.id] = job
    }

    private data class ProbeResult(val contentLength: Long, val acceptsRanges: Boolean)

    private fun probeServer(urlStr: String, userAgent: String?): ProbeResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
            }
            conn.connect()
            val length = conn.contentLengthLong
            val ranges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            ProbeResult(length, ranges)
        } catch (_: Exception) {
            ProbeResult(-1L, false)
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun downloadSegmented(
        item: DownloadItem,
        outFile: File,
        totalSize: Long,
        threads: Int,
        userAgent: String?
    ) = coroutineScope {
        RandomAccessFile(outFile, "rw").use { it.setLength(totalSize) }

        val chunkSize = totalSize / threads
        val downloaded = AtomicLong(0L)
        val lastReportTime = AtomicLong(System.currentTimeMillis())
        val lastReportBytes = AtomicLong(0L)

        val jobs = (0 until threads).map { part ->
            val start = part * chunkSize
            val end = if (part == threads - 1) totalSize - 1 else (start + chunkSize - 1)
            async(Dispatchers.IO) {
                val conn = (URL(item.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("Range", "bytes=$start-$end")
                    if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                }
                try {
                    conn.connect()
                    conn.inputStream.use { input ->
                        RandomAccessFile(outFile, "rw").use { raf ->
                            raf.seek(start)
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                raf.write(buffer, 0, read)
                                val totalNow = downloaded.addAndGet(read.toLong())
                                reportProgressThrottled(
                                    item.id, totalNow, totalSize, lastReportTime, lastReportBytes
                                )
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
        jobs.awaitAll()
    }

    private fun downloadSingleStream(
        item: DownloadItem,
        outFile: File,
        totalSize: Long,
        userAgent: String?
    ) {
        val conn = (URL(item.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
        }
        try {
            conn.connect()
            val resolvedTotal = if (totalSize > 0) totalSize else conn.contentLengthLong
            val lastReportTime = AtomicLong(System.currentTimeMillis())
            val lastReportBytes = AtomicLong(0L)
            var downloaded = 0L

            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        reportProgressThrottled(
                            item.id, downloaded, resolvedTotal, lastReportTime, lastReportBytes
                        )
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun reportProgressThrottled(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        lastTime: AtomicLong,
        lastBytes: AtomicLong
    ) {
        val now = System.currentTimeMillis()
        val prev = lastTime.get()
        if (now - prev >= 400 && lastTime.compareAndSet(prev, now)) {
            val deltaBytes = downloadedBytes - lastBytes.getAndSet(downloadedBytes)
            val elapsedMs = (now - prev).coerceAtLeast(1L)
            val speed = (deltaBytes * 1000L) / elapsedMs
            val current = _downloads.value.firstOrNull { it.id == id } ?: return
            saveAndPublish(
                current.copy(
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                    speedBytesPerSec = speed,
                    status = DownloadStatus.DOWNLOADING
                )
            )
        }
    }

    private fun saveAndPublish(item: DownloadItem) {
        database.upsertDownload(item)
        val updated = _downloads.value.toMutableList()
        val idx = updated.indexOfFirst { it.id == item.id }
        if (idx >= 0) updated[idx] = item else updated.add(0, item)
        _downloads.value = updated
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($counter)$ext")
            counter++
        }
        return candidate
    }
}
