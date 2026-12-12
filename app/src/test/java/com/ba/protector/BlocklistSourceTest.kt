package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class BlocklistSourceTest {
    @Test fun websiteUrlsBecomeDomainsWithoutPathsQueriesOrFragments() {
        assertEquals("example.com", BlocklistSource.domain("https://www.Example.com/path?a=1#part"))
        assertEquals("example.com", BlocklistSource.domain("example.com/path"))
        assertEquals("sub.example.com", BlocklistSource.domain("http://sub.example.com:8080/path"))
        assertEquals("xn--caf-dma.example", BlocklistSource.domain("https://café.example/path"))
    }

    @Test fun onlyWebsiteDomainsAreAccepted() {
        for (link in listOf("", "ftp://example.com/list", "https://user@example.com", "127.0.0.1",
            "https://[::1]", "localhost", "https://example.com:65536", "example.com other.example")) {
            assertNull(link, BlocklistSource.domain(link))
        }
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
