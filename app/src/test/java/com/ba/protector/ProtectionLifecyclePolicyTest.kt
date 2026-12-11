package com.ba.protector

import android.app.ApplicationExitInfo
import org.junit.Assert.*
import org.junit.Test

class ProtectionLifecyclePolicyTest {
    private fun snapshot(mode: ProtectionMode) = ProtectionSnapshot(mode, "Minha mensagem", 100L, 2_000L)

    @Test fun openingAppCanRecoverFromAnUpdateButNotAUserStop() {
        assertTrue(ProtectionLifecyclePolicy.shouldRecoverFromProcessExit(ApplicationExitInfo.REASON_PACKAGE_UPDATED))
        assertFalse(ProtectionLifecyclePolicy.shouldRecoverFromProcessExit(ApplicationExitInfo.REASON_USER_REQUESTED))
        assertFalse(ProtectionLifecyclePolicy.shouldRecoverFromProcessExit(ApplicationExitInfo.REASON_USER_STOPPED))
    }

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

    @Test fun systemCanRestorePreviouslyActiveFilterWithoutOpeningApp() {
        assertTrue(canStart(ProtectionMode.PROTECTED, VpnStartOrigin.SYSTEM_ALWAYS_ON))
        assertTrue(canStart(ProtectionMode.WAITING, VpnStartOrigin.SYSTEM_ALWAYS_ON))
        assertTrue(canStart(ProtectionMode.READY_TO_DISABLE, VpnStartOrigin.SYSTEM_ALWAYS_ON))
    }

    @Test fun automaticStartsRespectSavedPausesIncludingExactDeadline() {
        for (origin in listOf(VpnStartOrigin.RESTORE, VpnStartOrigin.SYSTEM_ALWAYS_ON)) {
            assertFalse(canStart(ProtectionMode.DISABLED_MANUAL, origin))
            assertFalse(canStart(ProtectionMode.DISABLED_UNTIL, origin, now = 1_999L))
            assertTrue(canStart(ProtectionMode.DISABLED_UNTIL, origin, now = 2_000L))
        }
        assertTrue(canStart(ProtectionMode.DISABLED_MANUAL, VpnStartOrigin.MANUAL))
        assertTrue(canStart(ProtectionMode.DISABLED_UNTIL, VpnStartOrigin.MANUAL))
    }

    @Test fun startsRequireAndroidAuthorizationAndCompletedSetup() {
        for (origin in VpnStartOrigin.entries) {
            assertFalse(canStart(ProtectionMode.PROTECTED, origin, authorized = false))
            assertFalse(ProtectionLifecyclePolicy.canStartVpn(
                snapshot(ProtectionMode.PROTECTED).copy(message = " "), 1_000L, origin, previouslyRevoked = false,
            ) { true })
        }
        assertFalse(canStart(ProtectionMode.SETUP_REQUIRED, VpnStartOrigin.SYSTEM_ALWAYS_ON))
        assertTrue(canStart(ProtectionMode.SETUP_REQUIRED, VpnStartOrigin.MANUAL))
    }

    @Test fun androidCanGrantNewAlwaysOnAuthorizationAfterRevocation() {
        assertFalse(canStart(ProtectionMode.PROTECTED, VpnStartOrigin.RESTORE, revoked = true))
        assertFalse(canStart(ProtectionMode.PROTECTED, VpnStartOrigin.SYSTEM_ALWAYS_ON, authorized = false, revoked = true))
        assertTrue(canStart(ProtectionMode.PROTECTED, VpnStartOrigin.SYSTEM_ALWAYS_ON, revoked = true))
        assertTrue(canStart(ProtectionMode.PROTECTED, VpnStartOrigin.MANUAL, revoked = true))
    }

    @Test fun refusedAutomaticStartsDoNotPrepareVpnAndReplaceAnotherApp() {
        assertFalse(ProtectionLifecyclePolicy.canStartVpn(
            snapshot(ProtectionMode.DISABLED_MANUAL), 1_000L, VpnStartOrigin.SYSTEM_ALWAYS_ON, previouslyRevoked = false,
        ) { error("Paused protection must leave the current VPN alone") })
        assertFalse(ProtectionLifecyclePolicy.canStartVpn(
            snapshot(ProtectionMode.PROTECTED), 1_000L, VpnStartOrigin.RESTORE, previouslyRevoked = true,
        ) { error("Revoked protection must leave the current VPN alone") })
    }

    private fun canStart(
        mode: ProtectionMode,
        origin: VpnStartOrigin,
        now: Long = 1_000L,
        authorized: Boolean = true,
        revoked: Boolean = false,
    ) = ProtectionLifecyclePolicy.canStartVpn(snapshot(mode), now, origin, revoked) { authorized }
}
