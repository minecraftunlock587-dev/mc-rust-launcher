package com.mcrustlauncher

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    private val REQ_CONTROL = 101
    private val REQ_SKIN = 102
    private val REQ_MOD = 103

    // Fixed 720p (16:9) render resolution for max FPS on 4GB RAM
    private val TARGET_WIDTH = 1280
    private val TARGET_HEIGHT = 720

    private lateinit var console: TextView
    private lateinit var scroll: ScrollView
    private lateinit var controlOverlay: PojavControlView
    private lateinit var closeOverlayBtn: Button

    @Suppress("DEPRECATION")
    private fun setFullscreen(enable: Boolean) {
        if (enable) {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("mc_rust_prefs", MODE_PRIVATE)
        val mainFrame = FrameLayout(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(36, 44, 36, 36)
        }

        val title = TextView(this).apply {
            text = "MC RUST LAUNCHER (1.21.1 Fabric)"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#4CAF50"))
            gravity = Gravity.CENTER
        }

        val safeXmx = try { NativeCore.getSafeXmxMb() } catch (_: Throwable) { 768 }
        val hwStatus = TextView(this).apply {
            text = try {
                "\n${NativeCore.getHardwareReport()}\nAuto-Tuned JVM RAM: -Xmx${safeXmx}M | Video: ${TARGET_WIDTH}x${TARGET_HEIGHT} (720p)\n"
            } catch (e: Throwable) {
                "\nRust Core Error: ${e.message}\n"
            }
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        val userInput = EditText(this).apply {
            hint = "Offline Username"
            setText(prefs.getString("offline_user", "steve"))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(24, 18, 24, 18)
            isSingleLine = true
        }

        val downloadBtn = Button(this).apply {
            text = "1. SETUP 1.21.1 + FABRIC"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            textSize = 13f
        }

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 6)
        }

        val importCtrlBtn = Button(this).apply {
            text = "IMPORT POJAV JSON"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#263238"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 8, 0)
            }
        }

        val importSkinBtn = Button(this).apply {
            text = "IMPORT STEVE SKIN"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#263238"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 0, 0)
            }
        }

        row1.addView(importCtrlBtn)
        row1.addView(importSkinBtn)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 10)
        }

        val importModBtn = Button(this).apply {
            text = "ADD FABRIC MOD (.JAR)"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#37474F"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 8, 0)
            }
        }

        val testCtrlBtn = Button(this).apply {
            text = "TEST POJAV CONTROLS"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#1565C0"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 0, 0)
            }
        }

        row2.addView(importModBtn)
        row2.addView(testCtrlBtn)

        console = TextView(this).apply {
            text = "[Ready] Resolution locked to ${TARGET_WIDTH}x${TARGET_HEIGHT} (720p, 16:9)."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 14, 0, 14)
        }
        scroll = ScrollView(this).apply { addView(console) }

        root.addView(title)
        root.addView(hwStatus)
        root.addView(userInput)
        root.addView(downloadBtn)
        root.addView(row1)
        root.addView(row2)
        root.addView(scroll)

        controlOverlay = PojavControlView(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.argb(230, 10, 10, 10))
        }

        closeOverlayBtn = Button(this).apply {
            text = "CLOSE"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#C62828"))
            setTextColor(Color.WHITE)
            visibility = View.GONE
            setOnClickListener {
                controlOverlay.visibility = View.GONE
                visibility = View.GONE
                setFullscreen(false)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        mainFrame.addView(root)
        mainFrame.addView(controlOverlay)
        mainFrame.addView(closeOverlayBtn, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { setMargins(0, 16, 0, 0) })

        setContentView(mainFrame)

        downloadBtn.setOnClickListener {
            val uname = userInput.text.toString().trim().ifEmpty { "steve" }
            prefs.edit().putString("offline_user", uname).apply()
            appendLog("Offline Account Saved: $uname (Steve)")
            downloadBtn.isEnabled = false
            downloadBtn.text = "CHECKING FILES..."
            Thread {
                try {
                    MinecraftDownloader.setup1211Fabric(filesDir) { appendLog(it) }
                    runOnUiThread {
                        downloadBtn.text = "1.21.1 + FABRIC READY ✓"
                        downloadBtn.isEnabled = true
                    }
                } catch (e: Throwable) {
                    appendLog("ERROR: ${e.message}")
                    runOnUiThread {
                        downloadBtn.text = "RETRY SETUP"
                        downloadBtn.isEnabled = true
                    }
                }
            }.start()
        }

        importCtrlBtn.setOnClickListener { openPicker(REQ_CONTROL, "*/*") }
        importSkinBtn.setOnClickListener { openPicker(REQ_SKIN, "image/png") }
        importModBtn.setOnClickListener { openPicker(REQ_MOD, "*/*") }

        testCtrlBtn.setOnClickListener {
            val ctrlFile = File(filesDir, "controls/default.json")
            if (!ctrlFile.exists()) {
                appendLog("Pehle 'IMPORT POJAV JSON' se apna control file select karo!")
                return@setOnClickListener
            }
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            setFullscreen(true)
            controlOverlay.visibility = View.VISIBLE
            closeOverlayBtn.visibility = View.VISIBLE

            // Wait for fullscreen landscape layout before placing buttons
            controlOverlay.postDelayed({
                val count = controlOverlay.loadFromPojavJson(ctrlFile) { btnName ->
                    appendLog("Pojav Control Pressed: $btnName")
                }
                appendLog("Loaded $count buttons in Fullscreen 720p mode!")
            }, 300)
        }
    }

    private fun openPicker(reqCode: Int, mime: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
        }
        startActivityForResult(intent, reqCode)
    }

    private fun getFileName(uri: Uri): String {
        var name = "file"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) name = c.getString(idx)
        }
        return name
    }

    private fun copyUriToFile(uri: Uri, dest: File) {
        dest.parentFile?.mkdirs()
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        val fileName = getFileName(uri)

        try {
            when (requestCode) {
                REQ_CONTROL -> {
                    copyUriToFile(uri, File(filesDir, "controls/default.json"))
                    appendLog("Pojav Controls Imported: $fileName ✓")
                }
                REQ_SKIN -> {
                    copyUriToFile(uri, File(filesDir, "skin/steve.png"))
                    appendLog("Steve Skin Imported: $fileName ✓")
                }
                REQ_MOD -> {
                    copyUriToFile(uri, File(filesDir, ".minecraft/mods/$fileName"))
                    appendLog("Fabric Mod Added: $fileName ✓")
                }
            }
        } catch (e: Throwable) {
            appendLog("Import Error: ${e.message}")
        }
    }

    private fun appendLog(msg: String) {
        runOnUiThread {
            console.append("\n> $msg")
            scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }
}
