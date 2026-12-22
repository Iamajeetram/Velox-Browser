package com.velox.browser.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.velox.browser.downloader.DownloadItem
import com.velox.browser.downloader.DownloadStatus

data class LinkEntry(
    val id: Long,
    val title: String,
    val url: String,
    val timestamp: Long
)

class BrowserDatabase(context: Context) :
    SQLiteOpenHelper(context, "velox_browser.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE downloads (
                id TEXT PRIMARY KEY,
                file_name TEXT NOT NULL,
                url TEXT NOT NULL,
                file_path TEXT NOT NULL,
                total_bytes INTEGER NOT NULL,
                downloaded_bytes INTEGER NOT NULL,
                status TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun toggleBookmark(title: String, url: String): Boolean {
        if (isBookmarked(url)) {
            writableDatabase.delete("bookmarks", "url = ?", arrayOf(url))
            return false
        }
        val cv = ContentValues().apply {
            put("title", title.ifBlank { url })
            put("url", url)
            put("timestamp", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return true
    }

    fun isBookmarked(url: String): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM bookmarks WHERE url = ? LIMIT 1", arrayOf(url)).use {
            return it.moveToFirst()
        }
    }

    fun getBookmarks(): List<LinkEntry> {
        val list = mutableListOf<LinkEntry>()
        readableDatabase.rawQuery("SELECT id, title, url, timestamp FROM bookmarks ORDER BY timestamp DESC", null).use { c ->
            while (c.moveToNext()) {
                list.add(LinkEntry(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3)))
            }
        }
        return list
    }

    fun deleteBookmark(id: Long) {
        writableDatabase.delete("bookmarks", "id = ?", arrayOf(id.toString()))
    }

    fun addHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("velox://")) return
        val cv = ContentValues().apply {
            put("title", title.ifBlank { url })
            put("url", url)
            put("timestamp", System.currentTimeMillis())
        }
        writableDatabase.insert("history", null, cv)
    }

    fun getHistory(limit: Int = 200): List<LinkEntry> {
        val list = mutableListOf<LinkEntry>()
        readableDatabase.rawQuery(
            "SELECT id, title, url, timestamp FROM history ORDER BY timestamp DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(LinkEntry(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3)))
            }
        }
        return list
    }

    fun clearHistory() {
        writableDatabase.delete("history", null, null)
    }

    fun upsertDownload(item: DownloadItem) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("file_name", item.fileName)
            put("url", item.url)
            put("file_path", item.filePath)
            put("total_bytes", item.totalBytes)
            put("downloaded_bytes", item.downloadedBytes)
            put("status", item.status.name)
            put("created_at", item.createdAt)
        }
        writableDatabase.insertWithOnConflict("downloads", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getDownloads(): List<DownloadItem> {
        val list = mutableListOf<DownloadItem>()
        readableDatabase.rawQuery(
            "SELECT id, file_name, url, file_path, total_bytes, downloaded_bytes, status, created_at FROM downloads ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val status = runCatching { DownloadStatus.valueOf(c.getString(6)) }
                    .getOrDefault(DownloadStatus.FAILED)
                list.add(
                    DownloadItem(
                        id = c.getString(0),
                        fileName = c.getString(1),
                        url = c.getString(2),
                        filePath = c.getString(3),
                        totalBytes = c.getLong(4),
                        downloadedBytes = c.getLong(5),
                        status = status,
                        createdAt = c.getLong(7)
                    )
                )
            }
        }
        return list
    }

    fun deleteDownload(id: String) {
        writableDatabase.delete("downloads", "id = ?", arrayOf(id))
    }
}
