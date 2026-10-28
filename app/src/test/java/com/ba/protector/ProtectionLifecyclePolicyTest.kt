package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class ProtectionLifecyclePolicyTest {
    private fun snapshot(mode: ProtectionMode) = ProtectionSnapshot(mode, "Minha mensagem", 100L, 2_000L)

    @Test fun expiredDateRequestsActivationAtExactDeadline() {
        assertTrue(ProtectionLifecyclePolicy.shouldReactivate(snapshot(ProtectionMode.DISABLED_UNTIL), 2_000L))
        assertFalse(ProtectionLifecyclePolicy.shouldReactivate(snapshot(ProtectionMode.DISABLED_UNTIL), 1_999L))
        assertFalse(ProtectionLifecyclePolicy.shouldReactivate(snapshot(ProtectionMode.DISABLED_MANUAL), 9_000L))
    }

    @Test fun sameBootPreservesWait() {
        val waiting = snapshot(ProtectionMode.WAITING)
        assertEquals(waiting, ProtectionLifecyclePolicy.reconcileBoot(waiting, "boot-1", "boot-1", 600L))
    }

    @Test fun changedBootRestartsWaitEvenWhenNewUptimeExceedsOldUptime() {
        val actual = ProtectionLifecyclePolicy.reconcileBoot(snapshot(ProtectionMode.WAITING), "boot-1", "boot-2", 9_000L)
        assertEquals(ProtectionMode.WAITING, actual.mode)
        assertEquals(9_000L, actual.waitStartedElapsedMs)
        assertNull(actual.disableUntilEpochMs)
        assertEquals("Minha mensagem", actual.message)
    }

    @Test fun readyFromPreviousBootRequiresAnotherWait() {
        val actual = ProtectionLifecyclePolicy.reconcileBoot(snapshot(ProtectionMode.READY_TO_DISABLE), "boot-1", "boot-2", 20L)
        assertEquals(ProtectionMode.WAITING, actual.mode)
        assertEquals(20L, actual.waitStartedElapsedMs)
    }

    @Test fun missingMarkerCannotAuthorizeOldWait() {
        val actual = ProtectionLifecyclePolicy.reconcileBoot(snapshot(ProtectionMode.WAITING), null, "boot-2", 500L)
        assertEquals(500L, actual.waitStartedElapsedMs)
    }

    @Test fun bootChangeDoesNotAlterManualDisable() {
        val disabled = snapshot(ProtectionMode.DISABLED_MANUAL)
        assertEquals(disabled, ProtectionLifecyclePolicy.reconcileBoot(disabled, "boot-1", "boot-2", 20L))
    }

    @Test fun rebootRestoresPreviouslyRequestedProtection() {
        val now = 1_000L
        for (mode in listOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING,
                ProtectionMode.READY_TO_DISABLE, ProtectionMode.PROTECTION_ERROR)) {
            assertTrue(mode.name, ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot(mode), now))
        }
    }

    @Test fun rebootRespectsUserChosenDisableState() {
        assertFalse(ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot(ProtectionMode.DISABLED_MANUAL), 3_000L))
        assertFalse(ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot(ProtectionMode.DISABLED_UNTIL), 1_999L))
        assertTrue(ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot(ProtectionMode.DISABLED_UNTIL), 2_000L))
        assertFalse(ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot(ProtectionMode.SETUP_REQUIRED), 3_000L))
        assertFalse(ProtectionLifecyclePolicy.shouldRestoreAfterBoot(
            snapshot(ProtectionMode.PROTECTED).copy(message = " "), 3_000L))
    }
}
