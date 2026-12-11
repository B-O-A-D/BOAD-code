package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionUpdateRecoveryTest {
    @Test fun retriesUntilAuthorizationReturnsAndTheTunnelIsUp() {
        val pending = ArrayDeque<() -> Unit>()
        var authorized = false
        var running = false
        var starts = 0
        var completions = 0

        ProtectionUpdateRecovery.run(
            tryRestore = {
                if (authorized && !running) {
                    starts++
                    running = true
                    false
                } else running
            },
            schedule = { _, retry -> pending.addLast(retry) },
            finish = { completions++ },
        )

        assertEquals(0, starts)
        authorized = true
        pending.removeFirst().invoke()
        assertEquals(1, starts)
        assertEquals(0, completions)
        pending.removeFirst().invoke()
        assertEquals(1, starts)
        assertEquals(1, completions)
        assertEquals(0, pending.size)
    }

    @Test fun stopsAfterABoundedWindowWhenTheTunnelNeverComesUp() {
        val pending = ArrayDeque<() -> Unit>()
        var attempts = 0
        var totalDelayMs = 0L
        var completions = 0

        ProtectionUpdateRecovery.run(
            tryRestore = { attempts++; false },
            schedule = { delay, retry ->
                totalDelayMs += delay
                pending.addLast(retry)
            },
            finish = { completions++ },
        )

        repeat(6) { pending.removeFirstOrNull()?.invoke() }
        assertEquals(4, attempts)
        assertEquals(1, completions)
        assertEquals(0, pending.size)
        assertEquals(3_500L, totalDelayMs)
    }

    @Test fun stopsImmediatelyWhenProtectionIsAlreadyRunningOrShouldStayPaused() {
        var completions = 0
        ProtectionUpdateRecovery.run(
            tryRestore = { true },
            schedule = { _, _ -> error("Recovery already finished") },
            finish = { completions++ },
        )
        assertEquals(1, completions)
    }
}
