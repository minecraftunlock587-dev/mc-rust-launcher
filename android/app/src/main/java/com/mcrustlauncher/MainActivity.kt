package com.mcrustlauncher

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(40, 60, 40, 40)
        }

        val title = TextView(this).apply {
            text = "MC RUST LAUNCHER (1.21.1 Fabric)"
            textSize = 20f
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
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        val downloadBtn = Button(this).apply {
            text = "DOWNLOAD 1.21.1 + FABRIC"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            textSize = 15f
        }

        val console = TextView(this).apply {
            text = "\n[Console Ready]\nTap button above to download official Minecraft 1.21.1 & Fabric."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 24, 0, 24)
        }

        val scroll = ScrollView(this).apply {
            addView(console)
        }

        fun appendLog(msg: String) {
            runOnUiThread {
                console.append("\n> $msg")
                scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
            }
        }

        downloadBtn.setOnClickListener {
            downloadBtn.isEnabled = false
            downloadBtn.text = "DOWNLOADING..."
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
                        downloadBtn.text = "RETRY DOWNLOAD"
                        downloadBtn.isEnabled = true
                    }
                }
            }.start()
        }

        root.addView(title)
        root.addView(hwStatus)
        root.addView(downloadBtn)
        root.addView(scroll)
        setContentView(root)
    }
}
