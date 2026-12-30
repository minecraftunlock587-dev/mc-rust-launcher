package com.mcrustlauncher

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object MinecraftDownloader {
    private const val MOJANG_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private const val FABRIC_META = "https://meta.fabricmc.net/v2/versions/loader/1.21.1"

    private fun fetchText(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "McRustLauncher/0.1")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun downloadFile(urlStr: String, dest: File, onProgress: ((String) -> Unit)? = null) {
        dest.parentFile?.mkdirs()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "McRustLauncher/0.1")
        }
        val totalBytes = conn.contentLengthLong
        var downloaded = 0L
        var lastPercent = -1

        conn.inputStream.use { input ->
            FileOutputStream(dest).use { output ->
                val buffer = ByteArray(16384)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (onProgress != null && totalBytes > 0) {
                        val pct = ((downloaded * 100) / totalBytes).toInt()
                        if (pct >= lastPercent + 20) {
                            lastPercent = pct
                            onProgress("Downloading: $pct% (${downloaded / (1024 * 1024)} MB)")
                        }
                    }
                }
            }
        }
    }

    private fun mavenToPath(mavenName: String): String {
        val parts = mavenName.split(":")
        val group = parts[0].replace('.', '/')
        val artifact = parts[1]
        val version = parts[2]
        return "$group/$artifact/$version/$artifact-$version.jar"
    }

    fun setup1211Fabric(baseDir: File, log: (String) -> Unit) {
        val mcDir = File(baseDir, ".minecraft")
        val versionDir = File(mcDir, "versions/1.21.1-fabric")
        val libsDir = File(mcDir, "libraries")
        val modsDir = File(mcDir, "mods")
        val controlsDir = File(baseDir, "controls")
        val skinDir = File(baseDir, "skin")

        versionDir.mkdirs()
        libsDir.mkdirs()
        modsDir.mkdirs()
        controlsDir.mkdirs()
        skinDir.mkdirs()

        // 1. Mojang 1.21.1 metadata + client.jar
        val vJsonFile = File(versionDir, "1.21.1.json")
        val vJsonText = if (vJsonFile.exists()) {
            vJsonFile.readText()
        } else {
            log("1. Fetching Mojang 1.21.1 metadata...")
            val manifest = JSONObject(fetchText(MOJANG_MANIFEST))
            val versions = manifest.getJSONArray("versions")
            var vUrl: String? = null
            for (i in 0 until versions.length()) {
                val v = versions.getJSONObject(i)
                if (v.getString("id") == "1.21.1") {
                    vUrl = v.getString("url")
                    break
                }
            }
            if (vUrl == null) throw RuntimeException("1.21.1 not found!")
            fetchText(vUrl).also { vJsonFile.writeText(it) }
        }

        val vJson = JSONObject(vJsonText)
        val clientJar = File(versionDir, "1.21.1.jar")
        if (!clientJar.exists() || clientJar.length() < 10_000_000) {
            val clientUrl = vJson.getJSONObject("downloads").getJSONObject("client").getString("url")
            log("2. Downloading 1.21.1.jar...")
            downloadFile(clientUrl, clientJar, log)
        } else {
            log("2. 1.21.1.jar ready ✓")
        }

        // 2. Fabric Loader metadata
        val fabricFile = File(versionDir, "fabric-profile.json")
        val fabricText = if (fabricFile.exists()) {
            fabricFile.readText()
        } else {
            log("3. Fetching Fabric Loader...")
            val fabricArr = JSONArray(fetchText(FABRIC_META))
            val loaderVer = fabricArr.getJSONObject(0).getJSONObject("loader").getString("version")
            val pUrl = "https://meta.fabricmc.net/v2/versions/loader/1.21.1/$loaderVer/profile/json"
            fetchText(pUrl).also { fabricFile.writeText(it) }
        }
        val fabricJson = JSONObject(fabricText)

        // 3. Download Mojang Libraries (skip natives/OS-specific non-linux)
        val mcLibs = vJson.getJSONArray("libraries")
        log("4. Checking ${mcLibs.length()} Minecraft libraries...")
        var dlCount = 0
        for (i in 0 until mcLibs.length()) {
            val lib = mcLibs.getJSONObject(i)
            val artifact = lib.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
            val path = artifact.optString("path", "")
            val url = artifact.optString("url", "")
            if (path.isEmpty() || url.isEmpty()) continue
            if (path.contains("natives-windows") || path.contains("natives-macos")) continue

            val dest = File(libsDir, path)
            if (!dest.exists() || dest.length() == 0L) {
                downloadFile(url, dest)
                dlCount++
                if (dlCount % 10 == 0) log("   Downloaded $dlCount libraries...")
            }
        }

        // 4. Download Fabric Libraries
        val fLibs = fabricJson.getJSONArray("libraries")
        log("5. Checking ${fLibs.length()} Fabric libraries...")
        for (i in 0 until fLibs.length()) {
            val lib = fLibs.getJSONObject(i)
            val name = lib.optString("name", "")
            val baseUrl = lib.optString("url", "https://maven.fabricmc.net/")
            if (name.isEmpty()) continue

            val relPath = mavenToPath(name)
            val dest = File(libsDir, relPath)
            if (!dest.exists() || dest.length() == 0L) {
                val fullUrl = if (baseUrl.endsWith("/")) "$baseUrl$relPath" else "$baseUrl/$relPath"
                downloadFile(fullUrl, dest)
                dlCount++
            }
        }

        log("ALL READY! ($dlCount new libraries downloaded)")
        log("Pojav Controls folder: ${controlsDir.absolutePath}")
        log("Steve Skin folder: ${skinDir.absolutePath}")
    }
}
