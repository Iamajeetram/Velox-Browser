package com.velox.browser.downloader

import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.velox.browser.VeloxApp
import com.velox.browser.databinding.ActivityDownloadsBinding
import com.velox.browser.databinding.ItemDownloadBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDownloadsBinding
    private lateinit var adapter: DownloadsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDownloadsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnAddUrl.setOnClickListener { showAddUrlDialog() }

        val engine = VeloxApp.instance.downloadEngine
        adapter = DownloadsAdapter(
            onPauseResume = { item ->
                if (item.status == DownloadStatus.DOWNLOADING) {
                    engine.pause(item.id)
                } else {
                    engine.resume(item.id, VeloxApp.instance.prefs.downloadThreads)
                }
            },
            onDelete = { item -> engine.cancelAndDelete(item.id) }
        )

        binding.recyclerDownloads.layoutManager = LinearLayoutManager(this)
        binding.recyclerDownloads.adapter = adapter

        lifecycleScope.launch {
            engine.downloads.collectLatest { items ->
                adapter.submitList(items)
                binding.emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun showAddUrlDialog() {
        val input = EditText(this).apply {
            hint = "https://example.com/file.zip"
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Direct Fast Download")
            .setView(input)
            .setPositiveButton("Download") { _, _ ->
                val url = input.text?.toString()?.trim().orEmpty()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    DownloadService.enqueueDownload(this, url)
                    Toast.makeText(this, "Download queued", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Enter a valid http/https URL", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private class DownloadsAdapter(
        private val onPauseResume: (DownloadItem) -> Unit,
        private val onDelete: (DownloadItem) -> Unit
    ) : RecyclerView.Adapter<DownloadsAdapter.VH>() {

        private var items: List<DownloadItem> = emptyList()

        fun submitList(newItems: List<DownloadItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemDownloadBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val ctx = holder.itemView.context
            holder.binding.txtFileName.text = item.fileName
            holder.binding.progressBar.progress = item.progressPercent

            val downloadedStr = Formatter.formatShortFileSize(ctx, item.downloadedBytes)
            val totalStr = if (item.totalBytes > 0) Formatter.formatShortFileSize(ctx, item.totalBytes) else "?"
            val speedStr = if (item.speedBytesPerSec > 0) {
                " • ${Formatter.formatShortFileSize(ctx, item.speedBytesPerSec)}/s"
            } else {
                ""
            }
            holder.binding.txtMeta.text = "${item.status.name} • $downloadedStr / $totalStr$speedStr"

            val canToggle = item.status == DownloadStatus.DOWNLOADING ||
                item.status == DownloadStatus.PAUSED ||
                item.status == DownloadStatus.FAILED
            holder.binding.btnAction.visibility = if (canToggle) View.VISIBLE else View.GONE
            holder.binding.btnAction.text = if (item.status == DownloadStatus.DOWNLOADING) "Pause" else "Resume"
            holder.binding.btnAction.setOnClickListener { onPauseResume(item) }
            holder.binding.btnDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount(): Int = items.size

        class VH(val binding: ItemDownloadBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
