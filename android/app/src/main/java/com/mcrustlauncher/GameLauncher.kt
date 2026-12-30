package com.mcrustlauncher

import java.io.File

object GameLauncher {

    fun buildClasspath(baseDir: File): String {
        val mcDir = File(baseDir, ".minecraft")
        val libsDir = File(mcDir, "libraries")
        val clientJar = File(mcDir, "versions/1.21.1-fabric/1.21.1.jar")

        val jars = mutableListOf<String>()
        if (libsDir.exists()) {
            libsDir.walkTopDown()
                .filter { it.isFile && it.extension == "jar" }
                .forEach { jars.add(it.absolutePath) }
        }
        if (clientJar.exists()) {
            jars.add(clientJar.absolutePath)
        }
        return jars.joinToString(":")
    }

    fun launchFabric(
        baseDir: File,
        nativeLibDir: String,
        xmxMb: Int,
        username: String,
        log: (String) -> Unit
    ) {
        val mcDir = File(baseDir, ".minecraft")
        File(mcDir, "assets").mkdirs()

        val jreDir = File(baseDir, "jre21")
        val libJvm = JavaRuntimeManager.findLibJvm(jreDir)
            ?: throw RuntimeException("libjvm.so not found! Java 21 install failed.")

        val jreHome = libJvm.parentFile?.parentFile?.parentFile ?: jreDir
        val cp = buildClasspath(baseDir)
        val logFile = File(baseDir, "latest.log")

        log("Launching Fabric 1.21.1 (Natives: $nativeLibDir)...")

        val result = NativeCore.bootJvm(
            jreHome.absolutePath,
            mcDir.absolutePath,
            cp,
            username,
            xmxMb,
            logFile.absolutePath,
            nativeLibDir
        )
        log(result)
    }
}
