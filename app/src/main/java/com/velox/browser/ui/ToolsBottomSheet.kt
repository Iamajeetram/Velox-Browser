package com.velox.browser.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.velox.browser.VeloxApp
import com.velox.browser.databinding.BottomSheetToolsBinding

class ToolsBottomSheet(
    private val isBookmarked: Boolean,
    private val onToggleBookmark: () -> Unit,
    private val onOpenBookmarks: () -> Unit,
    private val onOpenHistory: () -> Unit,
    private val onOpenDownloads: () -> Unit,
    private val onOpenCustomize: () -> Unit,
    private val onOpenDevTools: () -> Unit,
    private val onFindInPage: () -> Unit,
    private val onShare: () -> Unit,
    private val onSettingsChanged: () -> Unit,
    private val onClearData: () -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetToolsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = BottomSheetToolsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = VeloxApp.instance.prefs

        binding.switchAdBlock.isChecked = prefs.isAdBlockEnabled
        binding.switchLiteMode.isChecked = prefs.isLiteMode
        binding.switchDesktop.isChecked = prefs.isDesktopMode
        binding.switchDarkMode.isChecked = prefs.isDarkMode
        binding.switchDevMode.isChecked = prefs.isDevModeEnabled
        binding.txtBlockedCount.text = "Blocked trackers/ads this session: ${VeloxApp.instance.adBlockEngine.blockedCount.get()}"
        binding.btnDevTools.visibility = if (prefs.isDevModeEnabled) View.VISIBLE else View.GONE

        binding.switchAdBlock.setOnCheckedChangeListener { _, checked ->
            prefs.isAdBlockEnabled = checked
            onSettingsChanged()
        }
        binding.switchLiteMode.setOnCheckedChangeListener { _, checked ->
            prefs.isLiteMode = checked
            onSettingsChanged()
        }
        binding.switchDesktop.setOnCheckedChangeListener { _, checked ->
            prefs.isDesktopMode = checked
            onSettingsChanged()
        }
        binding.switchDarkMode.setOnCheckedChangeListener { _, checked ->
            prefs.isDarkMode = checked
            dismiss()
            onSettingsChanged()
        }
        binding.switchDevMode.setOnCheckedChangeListener { _, checked ->
            prefs.isDevModeEnabled = checked
            binding.btnDevTools.visibility = if (checked) View.VISIBLE else View.GONE
            onSettingsChanged()
        }

        binding.btnCustomize.setOnClickListener { dismiss(); onOpenCustomize() }
        binding.btnDevTools.setOnClickListener { dismiss(); onOpenDevTools() }
        binding.btnBookmarkPage.text = if (isBookmarked) "Remove Bookmark" else "Bookmark Page"
        binding.btnBookmarkPage.setOnClickListener { dismiss(); onToggleBookmark() }
        binding.btnBookmarks.setOnClickListener { dismiss(); onOpenBookmarks() }
        binding.btnHistory.setOnClickListener { dismiss(); onOpenHistory() }
        binding.btnDownloads.setOnClickListener { dismiss(); onOpenDownloads() }
        binding.btnFindInPage.setOnClickListener { dismiss(); onFindInPage() }
        binding.btnShare.setOnClickListener { dismiss(); onShare() }
        binding.btnClearData.setOnClickListener { dismiss(); onClearData() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
