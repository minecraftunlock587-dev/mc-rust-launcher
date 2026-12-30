package com.mcrustlauncher

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import java.io.File

class GameActivity : Activity(), SurfaceHolder.Callback {

    private lateinit var surfaceView: SurfaceView
    private lateinit var controlOverlay: PojavControlView
    private lateinit var statusBanner: TextView
    private var launched = false

    @Suppress("DEPRECATION")
    private fun enableImmersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableImmersive()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        surfaceView = SurfaceView(this).apply {
            holder.setFixedSize(1280, 720)
            holder.addCallback(this@GameActivity)
        }

        controlOverlay = PojavControlView(this)

        statusBanner = TextView(this).apply {
            text = "Booting Minecraft 1.21.1 Fabric (720p Vulkan)..."
            textSize = 12f
            setTextColor(Color.parseColor("#A5D6A7"))
            setBackgroundColor(Color.argb(140, 0, 0, 0))
            setPadding(16, 8, 16, 8)
        }

        root.addView(surfaceView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        root.addView(controlOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        root.addView(statusBanner, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { setMargins(0, 12, 0, 0) })

        setContentView(root)

        // Load Pojav JSON controls on top of the game surface
        val ctrlFile = File(filesDir, "controls/default.json")
        if (ctrlFile.exists()) {
            controlOverlay.postDelayed({
                controlOverlay.loadFromPojavJson(ctrlFile) { btnName ->
                    runOnUiThread { statusBanner.text = "Key: $btnName" }
                }
            }, 300)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (launched) return
        launched = true

        val username = intent.getStringExtra("username") ?: "steve"
        val xmxMb = intent.getIntExtra("xmxMb", 640)
        val nativeLibDir = applicationInfo.nativeLibraryDir

        Thread {
            try {
                GameLauncher.launchFabric(
                    baseDir = filesDir,
                    nativeLibDir = nativeLibDir,
                    xmxMb = xmxMb,
                    username = username
                ) { msg ->
                    runOnUiThread { statusBanner.text = msg }
                }
            } catch (e: Throwable) {
                runOnUiThread { statusBanner.text = "Error: ${e.message}" }
            }
        }.start()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) {}
}
