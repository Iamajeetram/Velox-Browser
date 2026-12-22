package com.velox.browser.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.velox.browser.browser.BrowserTab
import com.velox.browser.databinding.BottomSheetTabsBinding
import com.velox.browser.databinding.ItemTabBinding

class TabsBottomSheet(
    private val tabs: List<BrowserTab>,
    private val activeIndex: Int,
    private val onSelectTab: (Int) -> Unit,
    private val onCloseTab: (Int) -> Unit,
    private val onNewTab: (Boolean) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetTabsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = BottomSheetTabsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.recyclerTabs.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerTabs.adapter = TabAdapter()

        binding.btnNewTab.setOnClickListener {
            dismiss()
            onNewTab(false)
        }
        binding.btnNewIncognito.setOnClickListener {
            dismiss()
            onNewTab(true)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private inner class TabAdapter : RecyclerView.Adapter<TabAdapter.VH>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemTabBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val tab = tabs[position]
            val prefix = if (tab.isIncognito) "[Private] " else ""
            holder.binding.txtTabTitle.text = "$prefix${tab.title}"
            holder.binding.txtTabUrl.text = if (tab.url == BrowserTab.HOME_URL) "Start Page" else tab.url
            holder.binding.root.alpha = if (position == activeIndex) 1.0f else 0.78f
            holder.itemView.setOnClickListener {
                dismiss()
                onSelectTab(position)
            }
            holder.binding.btnCloseTab.setOnClickListener {
                dismiss()
                onCloseTab(position)
            }
        }

        override fun getItemCount(): Int = tabs.size

        inner class VH(val binding: ItemTabBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
