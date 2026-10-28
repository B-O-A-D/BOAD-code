package com.ba.protector

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProtectionStateStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun updatingMessagePreservesProtectionAndWait() {
        val store = ProtectionStateStore(context, "message_edit_test")
        val original = ProtectionSnapshot(ProtectionMode.WAITING, "antes", 1234L, null)
        store.save(original)

        org.junit.Assert.assertTrue(store.updateMessage("  novo lembrete  "))

        assertEquals(original.copy(message = "novo lembrete"),
            ProtectionStateStore(context, "message_edit_test").load())
    }

    @Test
    fun blankMessageDoesNotReplaceSavedMessage() {
        val store = ProtectionStateStore(context, "message_blank_test")
        val original = ProtectionSnapshot(ProtectionMode.PROTECTED, "lembrete", null, null)
        store.save(original)
        try {
            store.updateMessage("   ")
            org.junit.Assert.fail("Blank message must be rejected")
        } catch (_: IllegalArgumentException) {
            assertEquals(original, store.load())
        }
    }

    @Test
    fun testInitialStateWithoutMessageRequiresSetup() {
        context.getSharedPreferences("protection_state_test", 0).edit().clear().commit()

        val snapshot = ProtectionStateStore(context, "protection_state_test").load()

        assertEquals(ProtectionMode.SETUP_REQUIRED, snapshot.mode)
        assertEquals("", snapshot.message)
        assertNull(snapshot.waitStartedElapsedMs)
        assertNull(snapshot.disableUntilEpochMs)
    }

    @Test
    fun testSaveAndRestorePreservesMessageModeAndTimestamps() {
        context.getSharedPreferences("protection_state_test", 0).edit().clear().commit()
        val store = ProtectionStateStore(context, "protection_state_test")
        val expected = ProtectionSnapshot(
            mode = ProtectionMode.DISABLED_UNTIL,
            message = "mensagem privada",
            waitStartedElapsedMs = 1234L,
            disableUntilEpochMs = 5678L,
        )

        store.save(expected)

        assertEquals(expected, ProtectionStateStore(context, "protection_state_test").load())
    }
}
