package com.mcrustlauncher

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.system.Os
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import net.kdt.pojavlaunch.utils.JREUtils
import org.lwjgl.glfw.CallbackBridge
import java.io.File

class GameActivity : Activity() {

    private var launched = false

    @Suppress("DEPRECATION")
    private fun hideSystemUI() {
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
        hideSystemUI()

        val username = intent.getStringExtra("username") ?: "steve"
        val xmxMb = intent.getIntExtra("xmxMb", 768)
        val nativeDir = applicationInfo.nativeLibraryDir

        try {
            Os.setenv("POJAV_RENDERER", "opengles2", true)
            Os.setenv("FORCE_VSYNC", "false", true)
            Os.setenv("POJAV_VSYNC_IN_ZINK", "0", true)
            Os.setenv("POJAV_BIG_CORE_AFFINITY", "0", true)
            Os.setenv("RENDERER", "opengles2", true)
            Os.setenv("POJAV_NATIVEDIR", nativeDir, true)
            Os.setenv("LIBGL_ES", "2", true)
            Os.setenv("LIBGL_GL", "21", true)
            Os.setenv("LIBGL_NOERROR", "1", true)
            Os.setenv("LIBGL_SHADERCONVERTER", "1", true)
            Os.setenv("LIBGL_NAME", "$nativeDir/libgl4es_114.so", true)
            Os.setenv("WINDOW_WIDTH", "1280", true)
            Os.setenv("WINDOW_HEIGHT", "720", true)
        } catch (_: Throwable) {}

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        val surfaceView = SurfaceView(this)
        surfaceView.holder.setFixedSize(1280, 720)
        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                try {
                    CallbackBridge.windowWidth = 1280
                    CallbackBridge.windowHeight = 720
                    CallbackBridge.physicalWidth = 1280
                    CallbackBridge.physicalHeight = 720
                    JREUtils.setupBridgeWindow(holder.surface)
                    CallbackBridge.nativeSendScreenSize(1280, 720)
                } catch (e: Throwable) {
                    runOnUiThread {
                        Toast.makeText(this@GameActivity, "BridgeErr: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }

                if (!launched) {
                    launched = true

                    Thread {
                        try {
                            Thread.sleep(1500)
                            val logFile = File(filesDir, "latest.log").absolutePath
                            Runtime.getRuntime().exec(arrayOf("sh", "-c", "logcat -v brief *:E >> $logFile"))
                        } catch (_: Throwable) {}
                    }.start()

                    Thread {
                        try {
                            val mcDir = File(filesDir, ".minecraft")
                            mcDir.mkdirs()
                            val bridgeJar = File(mcDir, "lwjgl-glfw-classes.jar")
                            assets.open("lwjgl-glfw-classes.jar").use { input ->
                                bridgeJar.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }
                        } catch (_: Throwable) {}

                        GameLauncher.launchFabric(
                            baseDir = filesDir,
                            nativeLibDir = nativeDir,
                            xmxMb = xmxMb,
                            username = username
                        ) { _ -> }
                        runOnUiThread { finish() }
                    }.start()
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                try {
                    CallbackBridge.nativeSendScreenSize(1280, 720)
                } catch (_: Throwable) {}
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                try {
                    JREUtils.releaseBridgeWindow()
                } catch (_: Throwable) {}
            }
        })

        val controlOverlay = PojavControlView(this)
        val ctrlFile = File(filesDir, "controls/default.json")

        root.addView(surfaceView)
        root.addView(controlOverlay)
        setContentView(root)

        if (ctrlFile.exists()) {
            controlOverlay.postDelayed({
                controlOverlay.loadFromPojavJson(ctrlFile) { _ -> }
            }, 300)
        }
    }
}
