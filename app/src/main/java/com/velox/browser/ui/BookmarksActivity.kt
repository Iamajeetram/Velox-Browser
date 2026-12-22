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

class BookmarksActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.title = "Bookmarks"
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnClearAll.visibility = View.GONE

        binding.recyclerList.layoutManager = LinearLayoutManager(this)
        refreshList()
    }

    private fun refreshList() {
        val entries = VeloxApp.instance.database.getBookmarks()
        binding.emptyView.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        binding.recyclerList.adapter = LinkAdapter(
            items = entries,
            onClick = { entry ->
                setResult(RESULT_OK, Intent().putExtra(EXTRA_SELECTED_URL, entry.url))
                finish()
            },
            onDelete = { entry ->
                VeloxApp.instance.database.deleteBookmark(entry.id)
                refreshList()
            }
        )
    }

    private class LinkAdapter(
        private val items: List<LinkEntry>,
        private val onClick: (LinkEntry) -> Unit,
        private val onDelete: (LinkEntry) -> Unit
    ) : RecyclerView.Adapter<LinkAdapter.VH>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemSimpleLinkBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.binding.txtTitle.text = item.title
            holder.binding.txtUrl.text = item.url
            holder.itemView.setOnClickListener { onClick(item) }
            holder.binding.btnRemove.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount(): Int = items.size

        class VH(val binding: ItemSimpleLinkBinding) : RecyclerView.ViewHolder(binding.root)
    }

    companion object {
        const val EXTRA_SELECTED_URL = "selected_url"
    }
}
