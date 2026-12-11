package com.ba.protector

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class UpdateReleaseTest {
    private val payload = "abc".toByteArray()
    private val validSha = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private fun release() = UpdateRelease.fromAsset("0.0.3", "boad-3.apk", validSha, 3)!!

    @Test fun dismissingPromptKeepsUpdateAvailableUntilItIsInstalled() {
        val release = release()
        assertTrue(release.shouldAnnounce(installedVersion = 2, announcedVersion = 0))
        assertFalse(release.shouldAnnounce(installedVersion = 2, announcedVersion = 3))
        assertTrue(release.isNewerThan(2))
        assertFalse(release.isNewerThan(3))
        assertFalse(release.isNewerThan(4))
    }

    @Test fun acceptsOnlyExpectedReleaseAndApkMetadata() {
        assertEquals(3, release().versionCode)
        assertNull(UpdateRelease.fromAsset("../0.0.3", "boad-3.apk", validSha, 3))
        assertNull(UpdateRelease.fromAsset("0.0.3", "../boad-3.apk", validSha, 3))
        assertNull(UpdateRelease.fromAsset("0.0.3", "boad-999999999999.apk", validSha, 3))
        assertNull(UpdateRelease.fromAsset("0.0.3", "boad-3.apk", "sha256:x", 3))
        assertNull(UpdateRelease.fromAsset("0.0.3", "boad-3.apk", validSha, 51L * 1024 * 1024))
    }

    @Test fun rejectsTamperedTruncatedAndOversizedDownloads() {
        val release = release()
        val bytes = ByteArrayOutputStream()
        release.copyVerifiedApk(ByteArrayInputStream(payload), bytes)
        assertArrayEquals(payload, bytes.toByteArray())
        for (invalid in listOf("abd", "ab", "abcd")) {
            assertThrows(IOException::class.java) {
                release.copyVerifiedApk(ByteArrayInputStream(invalid.toByteArray()), ByteArrayOutputStream())
            }
        }
    }
}
