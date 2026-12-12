package com.ba.protector

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

internal object BlocklistSource {
    const val MAX_DOWNLOAD_BYTES = 2 * 1024 * 1024
    private val hostsAddresses = setOf("0.0.0.0", "127.0.0.1", "::", "::1")
    private val localAliases = setOf("localhost", "localhost.localdomain", "ip6-localhost", "ip6-loopback")
    private val localNetworkEntries = mapOf(
        "255.255.255.255" to "broadcasthost",
        "fe00::0" to "ip6-localnet",
        "ff00::0" to "ip6-mcastprefix",
        "ff02::1" to "ip6-allnodes",
        "ff02::2" to "ip6-allrouters",
    )
    private val separators = Regex("\\s+")

    fun url(input: String): String? {
        if (input.length > 2_048) return null
        val uri = runCatching { URI(input.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.rawUserInfo != null ||
            uri.port !in setOf(-1, 443) || uri.rawQuery != null || uri.rawFragment != null) return null
        val parts = uri.rawPath?.removePrefix("/")?.split('/') ?: return null
        if (parts.any { it.isBlank() || it == "." || it == ".." }) return null
        val rawParts = when (uri.host?.lowercase(Locale.ROOT)) {
            "raw.githubusercontent.com" -> parts.takeIf { it.size >= 4 }
            "github.com" -> if (parts.size >= 5 && parts[2] == "blob") parts.take(2) + parts.drop(3) else null
            else -> null
        } ?: return null
        return "https://raw.githubusercontent.com/${rawParts.joinToString("/")}"
    }

    fun download(url: String): String {
        val connection = URI(url).toURL().openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept-Encoding", "identity")
        try {
            if (connection.responseCode != 200) throw IOException("Blocklist download failed")
            require(connection.contentLength <= MAX_DOWNLOAD_BYTES &&
                connection.contentType?.startsWith("text/html", ignoreCase = true) != true)
            return connection.inputStream.use(::readText)
        } finally {
            connection.disconnect()
        }
    }

    fun readText(input: InputStream): String {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        while (true) {
            if (System.nanoTime() - deadline >= 0) throw IOException("Blocklist download timed out")
            val count = input.read(buffer)
            if (count == -1) break
            require(output.size() + count <= MAX_DOWNLOAD_BYTES)
            output.write(buffer, 0, count)
        }
        return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(output.toByteArray())).toString()
    }

    fun validatedDomains(text: String): String {
        val domains = linkedSetOf<String>()
        for (line in text.removePrefix("\uFEFF").lineSequence()) {
            val entry = line.substringBefore('#').trim()
            if (entry.isEmpty()) continue
            val fields = entry.split(separators)
            if (fields.size == 2 && localNetworkEntries[fields[0]] == fields[1]) continue
            val hostsLine = fields.first() in hostsAddresses
            val names = if (hostsLine) fields.drop(1) else fields
            require(names.isNotEmpty() && (hostsLine || names.size == 1))
            for (name in names) {
                val domain = DomainBlocklistRepository.normalize(name)
                if (hostsLine && domain in localAliases) continue
                require(DomainBlocklistRepository.isDomain(domain) && domain.any { it in 'a'..'z' })
                domains.add(domain)
            }
        }
        require(domains.isNotEmpty())
        return domains.joinToString("\n")
    }

    fun canRemove(snapshot: ProtectionSnapshot, now: Long, vpnActive: Boolean): Boolean =
        !vpnActive && when (snapshot.mode) {
            ProtectionMode.DISABLED_MANUAL -> true
            ProtectionMode.DISABLED_UNTIL -> snapshot.disableUntilEpochMs?.let { it > now } == true
            else -> false
        }
}
