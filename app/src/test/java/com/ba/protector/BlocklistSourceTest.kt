package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class BlocklistSourceTest {
    @Test fun githubViewerAndRawLinksResolveToTheSameSource() {
        val raw = "https://raw.githubusercontent.com/owner/project/main/hosts"
        assertEquals(raw, BlocklistSource.url(raw))
        assertEquals(raw, BlocklistSource.url("https://github.com/owner/project/blob/main/hosts"))
    }

    @Test fun rejectsUntrustedHostsCredentialsAndPagesWithoutAFile() {
        for (url in listOf(
            "http://raw.githubusercontent.com/owner/project/main/hosts",
            "https://raw.githubusercontent.com.example.org/owner/project/main/hosts",
            "https://user@raw.githubusercontent.com/owner/project/main/hosts",
            "https://raw.githubusercontent.com/owner/project/main/hosts?token=secret",
            "https://github.com/owner/project",
        )) assertNull(url, BlocklistSource.url(url))
    }

    @Test fun validatesPlainDomainsAndHostsWithoutIncludingLocalAliases() {
        val text = "\uFEFF# Lista\n127.0.0.1 localhost\nff02::1 ip6-allnodes\n" +
            "0.0.0.0 Example.com\nextra.example\nEXTRA.EXAMPLE\n"
        val list = DomainBlocklistRepository(BlocklistSource.validatedDomains(text))
        assertEquals(setOf("example.com", "extra.example"), list.blockedDomains())
        assertTrue(list.shouldBlock("sub.example.com"))
        assertFalse(list.shouldBlock("allowed.example"))
    }

    @Test fun rejectsHtmlMalformedRowsAndEmptyFiles() {
        for (text in listOf("# comment\n", "<p>legitimate.example</p>", "valid.example\nnot an entry", "127.0.0.1 localhost")) {
            assertThrows(IllegalArgumentException::class.java) { BlocklistSource.validatedDomains(text) }
        }
    }

    @Test fun readsAtMostTheConfiguredDownloadLimit() {
        val bytes = ByteArray(BlocklistSource.MAX_DOWNLOAD_BYTES + 1)
        assertThrows(IllegalArgumentException::class.java) { BlocklistSource.readText(bytes.inputStream()) }
    }

    @Test fun onlyACompletedAndCurrentDeactivationAllowsRemoval() {
        fun allowed(mode: ProtectionMode, expires: Long? = null, vpnActive: Boolean = false) =
            BlocklistSource.canRemove(ProtectionSnapshot(mode, "Mensagem", null, expires), 100L, vpnActive)

        assertTrue(allowed(ProtectionMode.DISABLED_MANUAL))
        assertTrue(allowed(ProtectionMode.DISABLED_UNTIL, 101L))
        assertFalse(allowed(ProtectionMode.DISABLED_UNTIL, 100L))
        assertFalse(allowed(ProtectionMode.DISABLED_UNTIL))
        assertFalse(allowed(ProtectionMode.DISABLED_MANUAL, vpnActive = true))
        for (mode in listOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE,
            ProtectionMode.PROTECTION_ERROR, ProtectionMode.SETUP_REQUIRED)) assertFalse(allowed(mode))
    }
}
