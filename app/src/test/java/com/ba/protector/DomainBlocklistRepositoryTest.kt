package com.ba.protector

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DomainBlocklistRepositoryTest {
    @Test fun bundledListBlocksSuprLiveChatAndItsSubdomains() {
        val repository = DomainBlocklistRepository(File("src/main/res/raw/adult_domains.txt").readText())
        assertTrue(repository.shouldBlock("suprlivechat.tv"))
        assertTrue(repository.shouldBlock("www.suprlivechat.tv"))
    }

    @Test fun normalizesHostsFormatAndComments() {
        val repository = DomainBlocklistRepository("# fixture\n0.0.0.0 ADULT.EXAMPLE. # comment\n127.0.0.1 other.example\nadult.example\n")
        assertEquals(setOf("adult.example", "other.example"), repository.blockedDomains())
        assertTrue(repository.shouldBlock("WWW.Adult.Example."))
    }

    @Test fun blocksOnlyDomainBoundaries() {
        val repository = DomainBlocklistRepository("adult.example")
        assertTrue(repository.shouldBlock("adult.example"))
        assertTrue(repository.shouldBlock("video.adult.example"))
        assertFalse(repository.shouldBlock("notadult.example"))
        assertFalse(repository.shouldBlock("adult.example.safe.example"))
        assertFalse(repository.shouldBlock("safe.example"))
    }

    @Test fun ignoresInvalidEntriesAndLocalhost() {
        val repository = DomainBlocklistRepository("localhost\n0.0.0.0 localhost\nhttps://adult.example/path\n*.adult.example\n0.0.0.0 adult.example alias.example")
        assertEquals(setOf("adult.example", "alias.example"), repository.blockedDomains())
        assertFalse(repository.shouldBlock(""))
    }
}
