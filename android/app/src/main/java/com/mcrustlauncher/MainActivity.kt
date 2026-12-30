package com.mcrustlauncher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "MC RUST LAUNCHER (1.21.1 Fabric)"
            textSize = 20f
            setTextColor(Color.parseColor("#4CAF50"))
            gravity = Gravity.CENTER
        }

        val status = TextView(this).apply {
            text = try {
                "\n" + NativeCore.getHardwareReport()
            } catch (e: Throwable) {
                "\nError loading Rust Core:\n${e.message}"
            }
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        layout.addView(title)
        layout.addView(status)
        setContentView(layout)
    }
}
