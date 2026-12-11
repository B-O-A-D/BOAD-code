package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionUiPolicyTest {
    @Test
    fun activeStatesShowErrorWhenVpnIsMissing() {
        listOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE).forEach {
            assertEquals(ProtectionMode.PROTECTION_ERROR, ProtectionUiPolicy.visibleMode(it, false))
            assertEquals(it, ProtectionUiPolicy.visibleMode(it, true))
        }
    }

    @Test
    fun disabledAndSetupScreensDoNotClaimProtection() {
        listOf(ProtectionMode.SETUP_REQUIRED, ProtectionMode.DISABLED_MANUAL, ProtectionMode.DISABLED_UNTIL,
            ProtectionMode.PROTECTION_ERROR).forEach {
            assertEquals(it, ProtectionUiPolicy.visibleMode(it, false))
        }
    }

    @Test
    fun alwaysOnHidesPendingDisconnectWithoutClaimingAMissingTunnel() {
        for (mode in listOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) {
            assertEquals(ProtectionMode.PROTECTED, ProtectionUiPolicy.visibleMode(mode, true, alwaysOn = true))
            assertEquals(ProtectionMode.PROTECTION_ERROR, ProtectionUiPolicy.visibleMode(mode, false, alwaysOn = true))
        }
    }

    @Test
    fun countdownRoundsUpUntilFullSecondHasElapsed() {
        assertEquals("20:00", ProtectionUiPolicy.countdown(1_200_000L))
        assertEquals("20:00", ProtectionUiPolicy.countdown(1_199_999L))
        assertEquals("00:01", ProtectionUiPolicy.countdown(1L))
        assertEquals("00:00", ProtectionUiPolicy.countdown(0L))
        assertEquals("00:00", ProtectionUiPolicy.countdown(-1L))
    }
}
