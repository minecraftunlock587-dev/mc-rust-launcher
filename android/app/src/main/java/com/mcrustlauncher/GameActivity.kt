package com.mcrustlauncher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.system.Os
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import net.kdt.pojavlaunch.utils.JREUtils
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import kotlin.math.abs

class GameActivity : Activity() {

    private var launched = false
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var virtualCursorX = 802f
    private var virtualCursorY = 360f
    private var forceVirtualMouse = false

    private val gameWidth = 1604
    private val gameHeight = 720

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

    @SuppressLint("ClickableViewAccessibility")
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
            Os.setenv("WINDOW_WIDTH", gameWidth.toString(), true)
            Os.setenv("WINDOW_HEIGHT", gameHeight.toString(), true)
        } catch (_: Throwable) {}

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isMotionEventSplittingEnabled = true
        }

        val cursorView = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(3, Color.BLACK)
            }
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }

        fun updateCursorVisual(screenW: Int, screenH: Int) {
            cursorView.translationX = (virtualCursorX / gameWidth.toFloat()) * screenW - 12f
            cursorView.translationY = (virtualCursorY / gameHeight.toFloat()) * screenH - 12f
        }

        val surfaceView = SurfaceView(this)
        surfaceView.holder.setFixedSize(gameWidth, gameHeight)

        surfaceView.setOnTouchListener { v, event ->
            val w = v.width.coerceAtLeast(1)
            val h = v.height.coerceAtLeast(1)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val idx = event.actionIndex
                    if (activePointerId == MotionEvent.INVALID_POINTER_ID) {
                        activePointerId = event.getPointerId(idx)
                        val px = event.getX(idx)
                        val py = event.getY(idx)
                        lastTouchX = px
                        lastTouchY = py
                        downTouchX = px
                        downTouchY = py

                        if (!CallbackBridge.isGrabbing && !forceVirtualMouse) {
                            val gameX = (px / w) * gameWidth.toFloat()
                            val gameY = (py / h) * gameHeight.toFloat()
                            CallbackBridge.nativeSendCursorPos(gameX, gameY)
                            CallbackBridge.nativeSendMouseButton(0, 1, 0)
                        }
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        val px = event.getX(idx)
                        val py = event.getY(idx)

                        if (!CallbackBridge.isGrabbing && !forceVirtualMouse) {
                            val gameX = (px / w) * gameWidth.toFloat()
                            val gameY = (py / h) * gameHeight.toFloat()
                            CallbackBridge.nativeSendCursorPos(gameX, gameY)
                        } else {
                            val dx = (px - lastTouchX) * 1.4f
                            val dy = (py - lastTouchY) * 1.4f
                            lastTouchX = px
                            lastTouchY = py

                            if (forceVirtualMouse && !CallbackBridge.isGrabbing) {
                                virtualCursorX = (virtualCursorX + dx).coerceIn(0f, gameWidth.toFloat())
                                virtualCursorY = (virtualCursorY + dy).coerceIn(0f, gameHeight.toFloat())
                                updateCursorVisual(w, h)
                            } else {
                                virtualCursorX += dx
                                virtualCursorY += dy
                            }
                            CallbackBridge.nativeSendCursorPos(virtualCursorX, virtualCursorY)
                        }
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    val idx = event.actionIndex
                    if (event.getPointerId(idx) == activePointerId) {
                        val px = event.getX(idx)
                        val py = event.getY(idx)
                        activePointerId = MotionEvent.INVALID_POINTER_ID

                        if (!CallbackBridge.isGrabbing && !forceVirtualMouse) {
                            val gameX = (px / w) * gameWidth.toFloat()
                            val gameY = (py / h) * gameHeight.toFloat()
                            CallbackBridge.nativeSendCursorPos(gameX, gameY)
                            CallbackBridge.nativeSendMouseButton(0, 0, 0)
                        } else if (forceVirtualMouse && !CallbackBridge.isGrabbing) {
                            if (abs(px - downTouchX) < 18f && abs(py - downTouchY) < 18f) {
                                CallbackBridge.nativeSendMouseButton(0, 1, 0)
                                CallbackBridge.nativeSendMouseButton(0, 0, 0)
                            }
                        }
                    }
                }
            }
            true
        }

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                try {
                    CallbackBridge.windowWidth = gameWidth
                    CallbackBridge.windowHeight = gameHeight
                    CallbackBridge.physicalWidth = gameWidth
                    CallbackBridge.physicalHeight = gameHeight
                    JREUtils.setupBridgeWindow(holder.surface)
                    CallbackBridge.nativeSendScreenSize(gameWidth, gameHeight)
                } catch (e: Throwable) {
                    runOnUiThread {
                        Toast.makeText(this@GameActivity, "BridgeErr: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }

                if (!launched) {
                    launched = true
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
                    CallbackBridge.nativeSendScreenSize(gameWidth, gameHeight)
                } catch (_: Throwable) {}
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                try {
                    JREUtils.releaseBridgeWindow()
                } catch (_: Throwable) {}
            }
        })

        val controlOverlay = PojavControlView(this).apply {
            isMotionEventSplittingEnabled = true
            onMouseToggle = {
                forceVirtualMouse = !forceVirtualMouse
                cursorView.visibility = if (forceVirtualMouse) View.VISIBLE else View.GONE
                if (forceVirtualMouse) {
                    updateCursorVisual(surfaceView.width.coerceAtLeast(1), surfaceView.height.coerceAtLeast(1))
                }
                Toast.makeText(
                    this@GameActivity,
                    if (forceVirtualMouse) "Mouse Mode: ON" else "Mouse Mode: OFF",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        val ctrlFile = File(filesDir, "controls/default.json")

        root.addView(surfaceView)
        root.addView(controlOverlay)
        root.addView(cursorView, FrameLayout.LayoutParams(24, 24))
        setContentView(root)

        if (ctrlFile.exists()) {
            controlOverlay.postDelayed({
                controlOverlay.loadFromPojavJson(ctrlFile) { _ -> }
            }, 300)
        }
    }
}
