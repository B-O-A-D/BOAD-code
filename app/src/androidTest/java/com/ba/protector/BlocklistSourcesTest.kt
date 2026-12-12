package com.ba.protector

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BlocklistSourcesTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val id = "blocklist-test-${UUID.randomUUID()}"
    private val state = ProtectionStateStore(context, id)
    private val domain = "example.com"
    private val link = "https://www.example.com/path?query=1"

    @Test fun savedSitesCanOnlyBeRemovedAfterDeactivationAndPreserveOverlappingEntries() {
        val other = "sub.example.com"
        state.save(snapshot(ProtectionMode.PROTECTED))
        try {
            BlocklistSources(context, state, id).use { sources ->
                sources.add(link)
                sources.add(other)
                assertTrue(sources.shouldBlock("other.example.com"))
                assertFalse(sources.shouldBlock("elsewhere.example"))
                for (mode in listOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING,
                    ProtectionMode.READY_TO_DISABLE, ProtectionMode.PROTECTION_ERROR)) {
                    state.save(snapshot(mode))
                    assertThrows(IllegalStateException::class.java) { sources.remove(domain) }
                }
            }
            BlocklistSources(context, state, id).use { sources ->
                assertEquals(setOf(domain, other), sources.entries().toSet())
                state.save(snapshot(ProtectionMode.DISABLED_MANUAL))
                sources.remove(domain)
                assertFalse(sources.shouldBlock(domain))
                assertTrue(sources.shouldBlock(other))
                sources.remove("superlive.co")
                assertTrue(DomainBlocklistRepository(context).shouldBlock("superlive.co"))
            }
        } finally {
            context.deleteDatabase(id)
            context.getSharedPreferences(id, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun duplicateAndInvalidLinksCannotReplaceExistingProtection() {
        try {
            BlocklistSources(context, state, id).use { sources ->
                sources.add(link)
                assertThrows(IllegalStateException::class.java) { sources.add(domain) }
                assertThrows(IllegalArgumentException::class.java) { sources.add("file:///secret.txt") }
                assertTrue(sources.shouldBlock(domain))
                assertEquals(listOf(domain), sources.entries())
            }
        } finally {
            context.deleteDatabase(id)
        }
    }

    @Test fun upgradingFromAnEarlierTestBuildPreservesExistingEntries() {
        val previous = "https://raw.githubusercontent.com/owner/project/main/hosts"
        try {
            context.openOrCreateDatabase(id, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL("CREATE TABLE sources (url TEXT PRIMARY KEY NOT NULL, domains TEXT NOT NULL)")
                db.execSQL("INSERT INTO sources VALUES (?, ?)", arrayOf(previous, "previous.example"))
                db.version = 1
            }
            BlocklistSources(context, state, id).use { sources ->
                assertEquals(listOf(previous), sources.entries())
                sources.add(link)
                assertTrue(sources.shouldBlock("previous.example"))
                assertTrue(sources.shouldBlock(domain))
            }
        } finally {
            context.deleteDatabase(id)
        }
    }

    private fun snapshot(mode: ProtectionMode) = ProtectionSnapshot(mode, "Mensagem", null, null)
}
