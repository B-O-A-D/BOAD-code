package com.ba.protector

import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale

@ConsistentCopyVisibility
internal data class UpdateRelease private constructor(
    val versionName: String,
    val versionCode: Int,
    val assetName: String,
    val digest: String,
    val size: Long,
) {
    fun isNewerThan(installedVersion: Int) = versionCode > installedVersion

    fun shouldAnnounce(installedVersion: Int, announcedVersion: Int) =
        isNewerThan(installedVersion) && versionCode > announcedVersion

    fun copyVerifiedApk(source: InputStream, target: OutputStream) {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            if (Thread.currentThread().isInterrupted) throw InterruptedIOException()
            val count = source.read(buffer)
            if (count < 0) break
            total += count
            if (total > size) throw IOException("Update exceeds the expected size")
            hash.update(buffer, 0, count)
            target.write(buffer, 0, count)
        }
        val actual = hash.digest().joinToString("") { String.format(Locale.ROOT, "%02x", it.toInt() and 0xff) }
        if (total != size || "sha256:$actual" != digest) throw IOException("Update checksum or size mismatch")
    }

    companion object {
        private val versionTag = Regex("""[0-9]{1,9}\.[0-9]{1,9}\.[0-9]{1,9}""")
        private val apkName = Regex("""boad-([1-9][0-9]{0,9})\.apk""")
        private val sha256 = Regex("""sha256:[0-9a-f]{64}""")
        private const val MAX_APK_BYTES = 50L * 1024 * 1024

        fun fromAsset(tag: String, name: String, digest: String, size: Long): UpdateRelease? {
            if (!versionTag.matches(tag) || !sha256.matches(digest) || size !in 1..MAX_APK_BYTES) return null
            val versionCode = apkName.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            return UpdateRelease(tag, versionCode, name, digest, size)
        }
    }
}
