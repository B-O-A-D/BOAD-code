package com.ba.protector

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DomainBlocklistRepositoryTest {
    @Test fun bundledListBlocksSuperLiveAliasesAndTheirSubdomains() {
        val repository = DomainBlocklistRepository(File("src/main/res/raw/adult_domains.txt").readText())
        val domains = listOf(
            "superlivechat.tv", "superlive.chat", "suprlivechat.tv", "superlive24.com", "superlive99.com",
            "superlive.web.app", "superlive.firebaseapp.com", "sprlive.tv", "mlsafy.com", "download-app.me",
            "cherryliveapp.com", "zinoliveapp.co", "lizalive.com", "superlive.cam",
            "fanslive.chat", "vivalive.chat", "vinolive.chat",
        )
        for (domain in domains) {
            assertTrue("Should block $domain", repository.shouldBlock(domain))
            assertTrue("Should block subdomains of $domain", repository.shouldBlock("video.$domain"))
        }
        assertFalse(repository.shouldBlock("unrelated-project.web.app"))
        assertFalse(repository.shouldBlock("unrelated-project.firebaseapp.com"))
        assertFalse(repository.shouldBlock("superlivechat.tv.example.com"))
    }

    @Test fun bundledListBlocksReviewedAdultDomainsAtDomainBoundaries() {
        val repository = DomainBlocklistRepository(File("src/main/res/raw/adult_domains.txt").readText())
        val domains = listOf("privacy.com.br", "nsfw.com", "photodromm.com", "vietjav.co.uk", "xphim.co.uk")
        for (domain in domains) {
            assertTrue("Should block $domain", repository.shouldBlock(domain))
            assertTrue("Should block subdomains of $domain", repository.shouldBlock("www.$domain"))
        }
        assertFalse(repository.shouldBlock("privacy.com"))
        assertFalse(repository.shouldBlock("example.co.uk"))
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
