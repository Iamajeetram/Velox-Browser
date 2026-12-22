package com.velox.browser.ui

import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.velox.browser.R
import com.velox.browser.VeloxApp
import com.velox.browser.databinding.ActivityCustomizeBinding
import java.io.FileOutputStream

class CustomizeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomizeBinding

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val target = VeloxApp.instance.prefs.wallpaperFile()
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output)
                    }
                }
                refreshWallpaperPreview()
                Toast.makeText(this, "New Tab background updated", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Could not load image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomizeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener {
            saveTextFields()
            finish()
        }

        val prefs = VeloxApp.instance.prefs

        // Wallpaper controls
        refreshWallpaperPreview()
        binding.btnPickWallpaper.setOnClickListener {
            pickWallpaperLauncher.launch("image/*")
        }
        binding.btnResetWallpaper.setOnClickListener {
            prefs.wallpaperFile().delete()
            refreshWallpaperPreview()
            Toast.makeText(this, "Background reset to default", Toast.LENGTH_SHORT).show()
        }

        // Accent colors
        val accentMap = mapOf(
            binding.accentBlue to "#1A73E8",
            binding.accentGreen to "#0F9D58",
            binding.accentPurple to "#7B1FA2",
            binding.accentRed to "#D93025",
            binding.accentAmber to "#F29900",
            binding.accentSlate to "#37474F"
        )
        accentMap.forEach { (btn, hex) ->
            btn.setOnClickListener {
                prefs.accentColorHex = hex
                Toast.makeText(this, "Accent color applied", Toast.LENGTH_SHORT).show()
            }
        }

        // Switches
        binding.switchDarkMode.isChecked = prefs.isDarkMode
        binding.switchAdBlock.isChecked = prefs.isAdBlockEnabled
        binding.switchLiteMode.isChecked = prefs.isLiteMode
        binding.switchDesktop.isChecked = prefs.isDesktopMode
        binding.switchDevMode.isChecked = prefs.isDevModeEnabled
        binding.switchJavaScript.isChecked = prefs.isJavaScriptEnabled

        binding.switchDarkMode.setOnCheckedChangeListener { _, checked ->
            prefs.isDarkMode = checked
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
        binding.switchAdBlock.setOnCheckedChangeListener { _, checked -> prefs.isAdBlockEnabled = checked }
        binding.switchLiteMode.setOnCheckedChangeListener { _, checked -> prefs.isLiteMode = checked }
        binding.switchDesktop.setOnCheckedChangeListener { _, checked -> prefs.isDesktopMode = checked }
        binding.switchDevMode.setOnCheckedChangeListener { _, checked ->
            prefs.isDevModeEnabled = checked
            Toast.makeText(
                this,
                if (checked) "Developer Mode enabled" else "Developer Mode disabled",
                Toast.LENGTH_SHORT
            ).show()
        }
        binding.switchJavaScript.setOnCheckedChangeListener { _, checked -> prefs.isJavaScriptEnabled = checked }

        // Text Zoom (75% to 150%)
        binding.seekZoom.max = 75
        binding.seekZoom.progress = (prefs.textZoomPercent - 75).coerceIn(0, 75)
        binding.txtZoomLabel.text = "Text Zoom: ${prefs.textZoomPercent}%"
        binding.seekZoom.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 75 + progress
                prefs.textZoomPercent = value
                binding.txtZoomLabel.text = "Text Zoom: $value%"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        // Download Threads (1 to 8)
        binding.seekThreads.max = 7
        binding.seekThreads.progress = (prefs.downloadThreads - 1).coerceIn(0, 7)
        binding.txtThreadsLabel.text = "Fast Download Threads: ${prefs.downloadThreads}"
        binding.seekThreads.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 1 + progress
                prefs.downloadThreads = value
                binding.txtThreadsLabel.text = "Fast Download Threads: $value"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        // Search Engine
        when (prefs.searchEngine) {
            "duckduckgo" -> binding.radioDuckDuckGo.isChecked = true
            "bing" -> binding.radioBing.isChecked = true
            "brave" -> binding.radioBrave.isChecked = true
            else -> binding.radioGoogle.isChecked = true
        }
        binding.radioSearchEngine.setOnCheckedChangeListener { _, checkedId ->
            prefs.searchEngine = when (checkedId) {
                R.id.radioDuckDuckGo -> "duckduckgo"
                R.id.radioBing -> "bing"
                R.id.radioBrave -> "brave"
                else -> "google"
            }
        }

        // Custom Homepage & User-Agent
        binding.editHomepage.setText(prefs.customHomepage)
        binding.editCustomUa.setText(prefs.customUserAgent)

        binding.btnSaveAll.setOnClickListener {
            saveTextFields()
            Toast.makeText(this, "Customization saved", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun saveTextFields() {
        val prefs = VeloxApp.instance.prefs
        prefs.customHomepage = binding.editHomepage.text?.toString().orEmpty()
        prefs.customUserAgent = binding.editCustomUa.text?.toString().orEmpty()
    }

    private fun refreshWallpaperPreview() {
        val file = VeloxApp.instance.prefs.wallpaperFile()
        if (file.exists() && file.length() > 0) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            binding.imgWallpaperPreview.setImageBitmap(bmp)
        } else {
            binding.imgWallpaperPreview.setImageResource(R.drawable.ic_launcher_background)
        }
    }
}
