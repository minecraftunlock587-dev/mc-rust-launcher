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

    fun launchFabric(baseDir: File, xmxMb: Int, username: String, log: (String) -> Unit) {
        val jreDir = File(baseDir, "jre21")
        val libJvm = JavaRuntimeManager.findLibJvm(jreDir)
            ?: throw RuntimeException("libjvm.so not found! Java 21 install failed.")

        val cp = buildClasspath(baseDir)
        val jarCount = cp.split(":").count { it.isNotBlank() }

        log("Preparing Fabric 1.21.1 launch...")
        log("Player: $username (Offline / Steve) | RAM: -Xmx${xmxMb}M")
        log("Classpath loaded: $jarCount JAR files")
        log("Booting ARM64 Java 21 via Rust Core...")

        val result = NativeCore.bootJvm(libJvm.absolutePath, cp, xmxMb)
        log(result)
    }
}
