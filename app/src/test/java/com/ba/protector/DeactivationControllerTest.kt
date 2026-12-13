package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DeactivationControllerTest {
    @Test
    fun waitDurationMatchesBuildType() {
        val expected = if (BuildConfig.BUILD_TYPE in setOf("debug", "phoneTest"))
            20_000L else 1_200_000L
        assertEquals(expected, WAIT_DURATION_MS)
    }

    @Test
    fun requestPersistsWaitingWithMonotonicStartAndPersonalMessage() {
        val fixture = Fixture()

        val result = fixture.controller.request()

        assertEquals(ProtectionMode.WAITING, result.mode)
        assertEquals(50_000L, result.waitStartedElapsedMs)
        assertEquals("Lembre do seu objetivo", fixture.saved.message)
        assertEquals(result, fixture.saved)
    }

    @Test
    fun cancelClearsWaitAndKeepsProtection() {
        val fixture = Fixture()
        fixture.controller.request()

        val result = fixture.controller.cancel()

        assertEquals(ProtectionMode.PROTECTED, result.mode)
        assertNull(result.waitStartedElapsedMs)
        assertEquals(result, fixture.saved)
    }

    @Test
    fun remainingWaitUsesElapsedTimeAndSurvivesControllerRecreation() {
        val fixture = Fixture()
        fixture.controller.request()
        val recreated = fixture.newController()

        assertEquals(WAIT_DURATION_MS - 6_000L, recreated.remainingWaitMs(56_000L))
    }

    @Test
    fun oneMillisecondBeforeConfiguredWaitKeepsWaiting() {
        val fixture = Fixture()
        fixture.controller.request()

        val result = fixture.controller.completeWait(50_000L + WAIT_DURATION_MS - 1L)

        assertEquals(ProtectionMode.WAITING, result.mode)
        assertEquals(1L, fixture.controller.remainingWaitMs(50_000L + WAIT_DURATION_MS - 1L))
    }

    @Test
    fun exactlyConfiguredWaitMakesReadyWithoutDisablingProtection() {
        val fixture = Fixture()
        fixture.controller.request()

        val result = fixture.controller.completeWait(50_000L + WAIT_DURATION_MS)

        assertEquals(ProtectionMode.READY_TO_DISABLE, result.mode)
        assertNull(result.disableUntilEpochMs)
        assertEquals(result, fixture.saved)
        assertEquals(0L, fixture.controller.remainingWaitMs(50_000L + WAIT_DURATION_MS + 1L))
    }

    @Test
    fun elapsedClockRollbackCannotCompleteWait() {
        val fixture = Fixture()
        fixture.controller.request()

        assertEquals(WAIT_DURATION_MS, fixture.controller.remainingWaitMs(10_000L))
        assertEquals(ProtectionMode.WAITING, fixture.controller.completeWait(10_000L).mode)
    }

    @Test
    fun missingWaitTimestampCannotMakeReady() {
        val fixture = Fixture()
        fixture.saved = fixture.saved.copy(mode = ProtectionMode.WAITING)

        assertEquals(WAIT_DURATION_MS, fixture.controller.remainingWaitMs(2_000_000L))
        assertEquals(ProtectionMode.WAITING, fixture.controller.completeWait(2_000_000L).mode)
    }

    @Test
    fun disableBeforeReadyIsRejectedWithoutChangingSavedState() {
        val fixture = Fixture()
        fixture.controller.request()
        val waiting = fixture.saved

        assertThrows(IllegalStateException::class.java) {
            fixture.controller.disableManually()
        }
        assertThrows(IllegalStateException::class.java) {
            fixture.controller.disableUntil(2_000L, 1_000L)
        }
        assertEquals(waiting, fixture.saved)
    }

    @Test
    fun pastAndPresentReactivationDatesAreRejected() {
        val fixture = Fixture()
        fixture.makeReady()
        val ready = fixture.saved

        assertThrows(IllegalArgumentException::class.java) {
            fixture.controller.disableUntil(999L, 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            fixture.controller.disableUntil(1_000L, 1_000L)
        }
        assertEquals(ready, fixture.saved)
    }

    @Test
    fun futureDatePersistsDisabledUntilAndClearsWait() {
        val fixture = Fixture()
        fixture.makeReady()

        val result = fixture.controller.disableUntil(2_000L, 1_000L)

        assertEquals(ProtectionMode.DISABLED_UNTIL, result.mode)
        assertEquals(2_000L, result.disableUntilEpochMs)
        assertNull(result.waitStartedElapsedMs)
        assertEquals(result, fixture.saved)
    }

    @Test
    fun explicitManualDisablePersistsManualMode() {
        val fixture = Fixture()
        fixture.makeReady()

        val result = fixture.controller.disableManually()

        assertEquals(ProtectionMode.DISABLED_MANUAL, result.mode)
        assertNull(result.disableUntilEpochMs)
        assertNull(result.waitStartedElapsedMs)
        assertEquals(result, fixture.saved)
    }

    @Test
    fun reactivateClearsDisabledDateAndPreservesMessage() {
        val fixture = Fixture()
        fixture.makeReady()
        fixture.controller.disableUntil(2_000L, 1_000L)

        val result = fixture.controller.reactivate()

        assertEquals(ProtectionMode.PROTECTED, result.mode)
        assertNull(result.disableUntilEpochMs)
        assertNull(result.waitStartedElapsedMs)
        assertEquals("Lembre do seu objetivo", result.message)
        assertEquals(result, fixture.saved)
    }

    @Test
    fun repeatedRequestCannotRestartExistingWait() {
        val fixture = Fixture()
        fixture.controller.request()
        fixture.nowElapsedMs = 80_000L

        assertThrows(IllegalStateException::class.java) { fixture.controller.request() }
        assertEquals(50_000L, fixture.saved.waitStartedElapsedMs)
    }

    private class Fixture {
        var saved = ProtectionSnapshot(
            mode = ProtectionMode.PROTECTED,
            message = "Lembre do seu objetivo",
            waitStartedElapsedMs = null,
            disableUntilEpochMs = null,
        )
        var nowElapsedMs = 50_000L
        val controller = newController()

        fun newController() = DeactivationController(
            loadSnapshot = { saved },
            saveSnapshot = { saved = it },
            elapsedRealtimeMs = { nowElapsedMs },
        )

        fun makeReady() {
            controller.request()
            controller.completeWait(50_000L + WAIT_DURATION_MS)
        }
    }
}
