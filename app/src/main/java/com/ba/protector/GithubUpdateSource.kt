package com.ba.protector

import java.io.File
import java.io.IOException
import java.io.Reader
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal class GithubUpdateSource {
    fun latest(): UpdateRelease? {
        val connection = open(URL("https://api.github.com/repos/$REPOSITORY/releases/latest"))
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            when (val status = connection.responseCode) {
                404 -> return null
                200 -> Unit
                else -> throw IOException("GitHub release lookup failed: $status")
            }
            val release = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(readMetadata(it)) }
            if (release.getBoolean("draft") || release.getBoolean("prerelease")) return null
            val tag = release.getString("tag_name")
            val assets = release.getJSONArray("assets")
            val candidates = buildList {
                for (index in 0 until assets.length()) {
                    val asset = assets.getJSONObject(index)
                    if (asset.optString("state") != "uploaded") continue
                    val update = UpdateRelease.fromAsset(
                        tag, asset.optString("name"), asset.optString("digest"), asset.optLong("size", 0)
                    )
                    if (update != null) add(update)
                }
            }
            if (candidates.size != 1) throw IOException("Release must publish exactly one valid B.O.A.D. APK")
            return candidates.single()
        } finally {
            connection.disconnect()
        }
    }

    fun download(release: UpdateRelease, target: File) {
        val path = listOf("https://github.com", REPOSITORY, "releases/download", release.versionName, release.assetName)
        var url = URL(path.joinToString("/"))
        repeat(4) {
            if (url.protocol != "https" || url.host !in downloadHosts || url.userInfo != null ||
                (url.port != -1 && url.port != 443)
            ) throw IOException("Unexpected update download origin")
            val connection = open(url)
            try {
                when (val status = connection.responseCode) {
                    200 -> {
                        connection.inputStream.use { input ->
                            target.outputStream().use { output -> release.copyVerifiedApk(input, output) }
                        }
                        return
                    }
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location")
                            ?: throw IOException("Update redirect missing location")
                        url = URL(url, location)
                    }
                    else -> throw IOException("APK download failed: $status")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many APK download redirects")
    }

    private fun open(url: URL) = (url.openConnection() as HttpsURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 8_000
        readTimeout = 12_000
        setRequestProperty("User-Agent", "BOAD-Android")
        setRequestProperty("Accept-Encoding", "identity")
    }

    private fun readMetadata(reader: Reader): String {
        val result = StringBuilder()
        val buffer = CharArray(4096)
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) return result.toString()
            if (result.length + count > 256 * 1024) throw IOException("Release metadata too large")
            result.append(buffer, 0, count)
        }
    }

    private companion object {
        const val REPOSITORY = "JoseFabioGuimaraes/B.O.A.D-downloads"
        val downloadHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")
    }
}
