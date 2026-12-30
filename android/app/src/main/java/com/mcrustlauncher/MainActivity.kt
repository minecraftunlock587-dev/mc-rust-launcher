package com.mcrustlauncher

import android.app.Activity
import android.app.AlertDialog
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
    private val REQ_PACK = 104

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
            setPadding(36, 40, 36, 32)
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
            setPadding(24, 16, 24, 16)
            isSingleLine = true
        }

        val downloadBtn = Button(this).apply {
            text = "1. SETUP 1.21.1 + FABRIC"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
        }

        val javaBtn = Button(this).apply {
            text = "2. INSTALL JAVA 21 (ARM64)"
            setBackgroundColor(Color.parseColor("#E65100"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 8) }
        }

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 4)
        }

        val importCtrlBtn = Button(this).apply {
            text = "IMPORT POJAV JSON"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#263238"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 6, 0)
            }
        }

        val importSkinBtn = Button(this).apply {
            text = "IMPORT STEVE SKIN"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#263238"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 0, 0, 0)
            }
        }

        row1.addView(importCtrlBtn)
        row1.addView(importSkinBtn)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 4)
        }

        val manageModsBtn = Button(this).apply {
            text = "MODS (ADD / DELETE)"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#37474F"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 6, 0)
            }
        }

        val managePacksBtn = Button(this).apply {
            text = "RESOURCE PACKS"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#37474F"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(6, 0, 0, 0)
            }
        }

        row2.addView(manageModsBtn)
        row2.addView(managePacksBtn)

        val testCtrlBtn = Button(this).apply {
            text = "TEST POJAV CONTROLS"
            textSize = 11.5f
            setBackgroundColor(Color.parseColor("#1565C0"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 6, 0, 8) }
        }

        console = TextView(this).apply {
            text = "[Ready] Tap '2. INSTALL JAVA 21 (ARM64)' to setup Java Engine."
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 10, 0, 10)
        }
        scroll = ScrollView(this).apply { addView(console) }

        root.addView(title)
        root.addView(hwStatus)
        root.addView(userInput)
        root.addView(downloadBtn)
        root.addView(javaBtn)
        root.addView(row1)
        root.addView(row2)
        root.addView(testCtrlBtn)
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

        javaBtn.setOnClickListener {
            javaBtn.isEnabled = false
            javaBtn.text = "INSTALLING JAVA 21..."
            Thread {
                try {
                    JavaRuntimeManager.installJava21(filesDir) { appendLog(it) }
                    runOnUiThread {
                        javaBtn.text = "JAVA 21 ARM64 READY ✓"
                        javaBtn.isEnabled = true
                    }
                } catch (e: Throwable) {
                    appendLog("JAVA ERROR: ${e.message}")
                    runOnUiThread {
                        javaBtn.text = "RETRY JAVA 21"
                        javaBtn.isEnabled = true
                    }
                }
            }.start()
        }

        importCtrlBtn.setOnClickListener { openPicker(REQ_CONTROL, "*/*") }
        importSkinBtn.setOnClickListener { openPicker(REQ_SKIN, "image/png") }

        manageModsBtn.setOnClickListener {
            showFileManagerDialog(
                title = "Fabric Mods (Tap to Delete)",
                folder = File(filesDir, ".minecraft/mods"),
                addLabel = "+ ADD MOD (.JAR)",
                reqCode = REQ_MOD
            )
        }

        managePacksBtn.setOnClickListener {
            showFileManagerDialog(
                title = "Resource Packs (Tap to Delete)",
                folder = File(filesDir, ".minecraft/resourcepacks"),
                addLabel = "+ ADD PACK (.ZIP)",
                reqCode = REQ_PACK
            )
        }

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

            controlOverlay.postDelayed({
                val count = controlOverlay.loadFromPojavJson(ctrlFile) { btnName ->
                    appendLog("Pojav Control Pressed: $btnName")
                }
                appendLog("Loaded $count buttons in Fullscreen 720p mode!")
            }, 300)
        }
    }

    private fun showFileManagerDialog(title: String, folder: File, addLabel: String, reqCode: Int) {
        folder.mkdirs()
        val files = folder.listFiles()?.filter { it.isFile }?.sortedBy { it.name } ?: emptyList()

        val builder = AlertDialog.Builder(this).setTitle(title)
        if (files.isEmpty()) {
            builder.setMessage("Abhi koi file add nahi hai.")
        } else {
            val names = files.map { "${it.name} (${(it.length() / 1024).coerceAtLeast(1)} KB)" }.toTypedArray()
            builder.setItems(names) { _, which ->
                val target = files[which]
                AlertDialog.Builder(this)
                    .setTitle("Delete File?")
                    .setMessage("Kya '${target.name}' ko delete karna hai?")
                    .setPositiveButton("DELETE") { _, _ ->
                        if (target.delete()) {
                            appendLog("Deleted: ${target.name} 🗑️")
                        }
                    }
                    .setNegativeButton("CANCEL", null)
                    .show()
            }
        }
        builder.setPositiveButton(addLabel) { _, _ -> openPicker(reqCode, "*/*") }
        builder.setNegativeButton("CLOSE", null)
        builder.show()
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
                REQ_PACK -> {
                    copyUriToFile(uri, File(filesDir, ".minecraft/resourcepacks/$fileName"))
                    appendLog("Resource Pack Added: $fileName ✓")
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
