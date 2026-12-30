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

    private fun downloadFile(urlStr: String, dest: File, onProgress: (String) -> Unit) {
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
                    if (totalBytes > 0) {
                        val pct = ((downloaded * 100) / totalBytes).toInt()
                        if (pct >= lastPercent + 10) {
                            lastPercent = pct
                            val mb = downloaded / (1024 * 1024)
                            val totalMb = totalBytes / (1024 * 1024)
                            onProgress("Downloading 1.21.1.jar: $pct% ($mb/$totalMb MB)")
                        }
                    }
                }
            }
        }
    }

    fun setup1211Fabric(baseDir: File, log: (String) -> Unit) {
        val mcDir = File(baseDir, ".minecraft")
        val versionDir = File(mcDir, "versions/1.21.1-fabric")
        val modsDir = File(mcDir, "mods")
        versionDir.mkdirs()
        modsDir.mkdirs()

        log("1. Connecting to Mojang servers...")
        val manifest = JSONObject(fetchText(MOJANG_MANIFEST))
        val versions = manifest.getJSONArray("versions")
        var v1211Url: String? = null

        for (i in 0 until versions.length()) {
            val v = versions.getJSONObject(i)
            if (v.getString("id") == "1.21.1") {
                v1211Url = v.getString("url")
                break
            }
        }
        if (v1211Url == null) throw RuntimeException("Minecraft 1.21.1 not found!")

        log("2. Fetching 1.21.1 metadata...")
        val vJsonText = fetchText(v1211Url)
        File(versionDir, "1.21.1.json").writeText(vJsonText)
        val clientUrl = JSONObject(vJsonText)
            .getJSONObject("downloads")
            .getJSONObject("client")
            .getString("url")

        val clientJar = File(versionDir, "1.21.1.jar")
        if (clientJar.exists() && clientJar.length() > 10_000_000) {
            log("3. 1.21.1.jar already downloaded (${clientJar.length() / (1024 * 1024)} MB)")
        } else {
            log("3. Downloading official Minecraft 1.21.1.jar...")
            downloadFile(clientUrl, clientJar, log)
        }

        log("4. Fetching latest Fabric Loader for 1.21.1...")
        val fabricArr = JSONArray(fetchText(FABRIC_META))
        val loaderVersion = fabricArr.getJSONObject(0)
            .getJSONObject("loader")
            .getString("version")

        val profileUrl = "https://meta.fabricmc.net/v2/versions/loader/1.21.1/$loaderVersion/profile/json"
        val profileJson = fetchText(profileUrl)
        File(versionDir, "fabric-profile.json").writeText(profileJson)

        log("SUCCESS! Fabric Loader $loaderVersion ready.")
        log("Client JAR: ${clientJar.length() / (1024 * 1024)} MB")
        log("Mods Folder: ${modsDir.absolutePath}")
    }
}
