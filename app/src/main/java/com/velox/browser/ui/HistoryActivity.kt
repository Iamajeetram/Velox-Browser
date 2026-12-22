package com.velox.browser.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.velox.browser.VeloxApp
import com.velox.browser.data.LinkEntry
import com.velox.browser.databinding.ActivityListBinding
import com.velox.browser.databinding.ItemSimpleLinkBinding

class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.title = "History"
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnClearAll.visibility = View.VISIBLE
        binding.btnClearAll.setOnClickListener {
            VeloxApp.instance.database.clearHistory()
            refreshList()
        }

        binding.recyclerList.layoutManager = LinearLayoutManager(this)
        refreshList()
    }

    private fun refreshList() {
        val entries = VeloxApp.instance.database.getHistory()
        binding.emptyView.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        binding.recyclerList.adapter = HistoryAdapter(entries) { entry ->
            setResult(RESULT_OK, Intent().putExtra(BookmarksActivity.EXTRA_SELECTED_URL, entry.url))
            finish()
        }
    }

    private class HistoryAdapter(
        private val items: List<LinkEntry>,
        private val onClick: (LinkEntry) -> Unit
    ) : RecyclerView.Adapter<HistoryAdapter.VH>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemSimpleLinkBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.binding.txtTitle.text = item.title
            holder.binding.txtUrl.text = item.url
            holder.binding.btnRemove.visibility = View.GONE
            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = items.size

        class VH(val binding: ItemSimpleLinkBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
