package com.mcrustlauncher

import android.view.Surface

object NativeCore {
    init {
        try {
            System.loadLibrary("pojavexec")
        } catch (_: Throwable) {}
        System.loadLibrary("mclauncher_core")
    }

    @JvmStatic
    external fun getHardwareReport(): String

    @JvmStatic
    external fun getSafeXmxMb(): Int

    @JvmStatic
    external fun setGameSurface(surface: Surface, width: Int, height: Int): String

    @JvmStatic
    external fun bootJvm(
        jreHome: String,
        mcDir: String,
        classpath: String,
        username: String,
        xmxMb: Int,
        logPath: String,
        nativeLibDir: String
    ): String
}
