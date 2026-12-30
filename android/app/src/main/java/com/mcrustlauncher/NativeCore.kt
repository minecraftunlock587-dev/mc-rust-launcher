package com.mcrustlauncher

object NativeCore {
    init {
        System.loadLibrary("mclauncher_core")
    }

    @JvmStatic
    external fun getHardwareReport(): String

    @JvmStatic
    external fun getSafeXmxMb(): Int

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
