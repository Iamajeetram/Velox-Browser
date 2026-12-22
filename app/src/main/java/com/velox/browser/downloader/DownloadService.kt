package com.velox.browser.downloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.velox.browser.R
import com.velox.browser.VeloxApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra(EXTRA_URL)
        if (!url.isNullOrBlank()) {
            val app = VeloxApp.instance
            app.downloadEngine.enqueue(
                url = url,
                userAgent = intent.getStringExtra(EXTRA_USER_AGENT),
                contentDisposition = intent.getStringExtra(EXTRA_CONTENT_DISPOSITION),
                mimeType = intent.getStringExtra(EXTRA_MIME_TYPE),
                threads = app.prefs.downloadThreads
            )
        }

        startForeground(NOTIFICATION_ID, buildNotification("Downloading files…", 0, true))

        serviceScope.launch {
            VeloxApp.instance.downloadEngine.downloads.collectLatest { items ->
                val active = items.filter {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                }
                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val primary = active.first()
                    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    val title = if (active.size == 1) {
                        primary.fileName
                    } else {
                        "${active.size} active downloads"
                    }
                    nm.notify(
                        NOTIFICATION_ID,
                        buildNotification(title, primary.progressPercent, primary.totalBytes <= 0)
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Velox Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, progress: Int, indeterminate: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, DownloadsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(title)
            .setContentText(if (indeterminate) "Downloading…" else "$progress%")
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "velox_downloads"
        private const val NOTIFICATION_ID = 4041
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_USER_AGENT = "extra_ua"
        private const val EXTRA_CONTENT_DISPOSITION = "extra_cd"
        private const val EXTRA_MIME_TYPE = "extra_mime"

        fun enqueueDownload(
            context: Context,
            url: String,
            userAgent: String? = null,
            contentDisposition: String? = null,
            mimeType: String? = null
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_USER_AGENT, userAgent)
                putExtra(EXTRA_CONTENT_DISPOSITION, contentDisposition)
                putExtra(EXTRA_MIME_TYPE, mimeType)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
