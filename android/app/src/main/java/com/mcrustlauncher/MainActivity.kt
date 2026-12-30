package com.mcrustlauncher

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("mc_rust_prefs", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(40, 50, 40, 40)
        }

        val title = TextView(this).apply {
            text = "MC RUST LAUNCHER (1.21.1 Fabric)"
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#4CAF50"))
            gravity = Gravity.CENTER
        }

        val safeXmx = try { NativeCore.getSafeXmxMb() } catch (_: Throwable) { 768 }
        val hwStatus = TextView(this).apply {
            text = try {
                "\n${NativeCore.getHardwareReport()}\nAuto-Tuned JVM RAM: -Xmx${safeXmx}M\n"
            } catch (e: Throwable) {
                "\nRust Core Error: ${e.message}\n"
            }
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        val userInput = EditText(this).apply {
            hint = "Offline Username (e.g. Rijwanur)"
            setText(prefs.getString("offline_user", "Player"))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(24, 20, 24, 20)
            isSingleLine = true
        }

        val infoTag = TextView(this).apply {
            text = "Account: Offline Only | Skin: Steve (Wide) | Controls: Pojav JSON"
            textSize = 11f
            setTextColor(Color.parseColor("#81C784"))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 16)
        }

        val downloadBtn = Button(this).apply {
            text = "SETUP 1.21.1 + FABRIC + LIBRARIES"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            textSize = 14f
        }

        val console = TextView(this).apply {
            text = "\n[Ready] Enter offline username & tap Setup."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 20, 0, 20)
        }

        val scroll = ScrollView(this).apply { addView(console) }

        fun appendLog(msg: String) {
            runOnUiThread {
                console.append("\n> $msg")
                scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
            }
        }

        downloadBtn.setOnClickListener {
            val uname = userInput.text.toString().trim().ifEmpty { "Player" }
            prefs.edit().putString("offline_user", uname).apply()
            appendLog("Offline Account Saved: $uname (Steve Model)")

            downloadBtn.isEnabled = false
            downloadBtn.text = "DOWNLOADING LIBRARIES..."
            Thread {
                try {
                    MinecraftDownloader.setup1211Fabric(filesDir) { appendLog(it) }
                    runOnUiThread {
                        downloadBtn.text = "ALL FILES READY ✓"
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

        root.addView(title)
        root.addView(hwStatus)
        root.addView(userInput)
        root.addView(infoTag)
        root.addView(downloadBtn)
        root.addView(scroll)
        setContentView(root)
    }
}
