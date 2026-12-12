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
    private val url = "https://raw.githubusercontent.com/owner/project/main/hosts"
    private val viewer = "https://github.com/owner/project/blob/main/hosts"

    @Test fun savedSourcesCanOnlyBeRemovedAfterDeactivationAndPreserveOverlappingEntries() {
        val other = "https://raw.githubusercontent.com/owner/project/main/domains.txt"
        state.save(snapshot(ProtectionMode.PROTECTED))
        try {
            BlocklistSources(context, state, id).use { sources ->
                sources.add(url) { "extra-one.example\nshared.example" }
                sources.add(other) { "shared.example" }
                assertTrue(sources.shouldBlock("sub.extra-one.example"))
                for (mode in listOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING,
                    ProtectionMode.READY_TO_DISABLE, ProtectionMode.PROTECTION_ERROR)) {
                    state.save(snapshot(mode))
                    assertThrows(IllegalStateException::class.java) { sources.remove(viewer) }
                }
            }
            BlocklistSources(context, state, id).use { sources ->
                assertEquals(setOf(url, other), sources.urls().toSet())
                state.save(snapshot(ProtectionMode.DISABLED_MANUAL))
                sources.remove(viewer)
                assertFalse(sources.shouldBlock("extra-one.example"))
                assertTrue(sources.shouldBlock("shared.example"))
                assertTrue(DomainBlocklistRepository(context).shouldBlock("superlive.co"))
            }
        } finally {
            context.deleteDatabase(id)
            context.getSharedPreferences(id, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun duplicateAndFailedImportsCannotReplaceExistingProtection() {
        try {
            BlocklistSources(context, state, id).use { sources ->
                sources.add(url) { "original.example" }
                assertThrows(IllegalStateException::class.java) {
                    sources.add(viewer) { throw AssertionError("Duplicate import attempted a download") }
                }
                assertThrows(IllegalArgumentException::class.java) {
                    sources.add("https://raw.githubusercontent.com/owner/project/main/other.txt") { "<html>" }
                }
                assertTrue(sources.shouldBlock("original.example"))
                assertEquals(listOf(url), sources.urls())
            }
        } finally {
            context.deleteDatabase(id)
        }
    }

    private fun snapshot(mode: ProtectionMode) = ProtectionSnapshot(mode, "Mensagem", null, null)
}
