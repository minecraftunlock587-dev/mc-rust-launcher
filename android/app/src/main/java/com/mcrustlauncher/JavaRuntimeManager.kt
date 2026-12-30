package com.mcrustlauncher

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

object JavaRuntimeManager {
    private const val JRE21_URL =
        "https://github.com/QuestCraftPlusPlus/android-openjdk-build-multiarch/releases/download/jre22-6.0.0/JRE-21.zip"

    fun findLibJvm(jreDir: File): File? {
        if (!jreDir.exists()) return null
        return jreDir.walkTopDown().firstOrNull { it.isFile && it.name == "libjvm.so" }
    }

    fun installJava21(baseDir: File, log: (String) -> Unit) {
        val jreDir = File(baseDir, "jre21")
        val existingJvm = findLibJvm(jreDir)
        if (existingJvm != null) {
            log("Java 21 ARM64 already installed ✓")
            log("libjvm.so: ${existingJvm.absolutePath}")
            return
        }

        jreDir.mkdirs()
        val zipFile = File(baseDir, "jre21_temp.zip")

        log("1. Downloading Android ARM64 Java 21 (~39 MB)...")
        val conn = (URL(JRE21_URL).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20000
            readTimeout = 60000
            setRequestProperty("User-Agent", "McRustLauncher/0.1")
        }

        val totalBytes = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1

        conn.inputStream.use { input ->
            FileOutputStream(zipFile).use { output ->
                val buf = ByteArray(32768)
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    output.write(buf, 0, r)
                    downloaded += r
                    if (totalBytes > 0) {
                        val pct = ((downloaded * 100) / totalBytes).toInt()
                        if (pct >= lastPct + 10) {
                            lastPct = pct
                            log("   Java 21 Download: $pct% (${downloaded / (1024 * 1024)} MB)")
                        }
                    }
                }
            }
        }

        log("2. Extracting Java 21 Runtime (wait a few seconds)...")
        var fileCount = 0
        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            val buf = ByteArray(32768)
            while (true) {
                val entry = zis.nextEntry ?: break
                val outFile = File(jreDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val r = zis.read(buf)
                            if (r == -1) break
                            fos.write(buf, 0, r)
                        }
                    }
                    if (outFile.name.endsWith(".so") || outFile.parentFile?.name == "bin") {
                        outFile.setExecutable(true, false)
                    }
                    fileCount++
                }
                zis.closeEntry()
            }
        }

        zipFile.delete()
        val libJvm = findLibJvm(jreDir)
        if (libJvm != null) {
            log("SUCCESS! Java 21 ARM64 Ready ($fileCount files extracted) ✓")
            log("Engine: ${libJvm.absolutePath}")
        } else {
            log("Extracted $fileCount files, but libjvm.so not found!")
        }
    }
}
