package com.mcrustlauncher

object NativeCore {
    init {
        System.loadLibrary("mclauncher_core")
    }

    @JvmStatic
    external fun getHardwareReport(): String

    @JvmStatic
    external fun getSafeXmxMb(): Int
}
