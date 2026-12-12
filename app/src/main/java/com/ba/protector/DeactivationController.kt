package com.ba.protector

import android.os.SystemClock

val WAIT_DURATION_MS: Long = BuildConfig.WAIT_DURATION_MS

class DeactivationController(
    private val loadSnapshot: () -> ProtectionSnapshot,
    private val saveSnapshot: (ProtectionSnapshot) -> Unit,
    private val elapsedRealtimeMs: () -> Long,
) {
    constructor(
        store: ProtectionStateStore,
        elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    ) : this(store::load, store::save, elapsedRealtimeMs)

    fun request(): ProtectionSnapshot {
        val snapshot = loadSnapshot()
        check(snapshot.mode == ProtectionMode.PROTECTED) {
            "A deactivation request requires active protection."
        }
        val nowElapsedMs = elapsedRealtimeMs()
        require(nowElapsedMs >= 0L) { "Elapsed time must be non-negative." }
        return persist(snapshot.copy(
            mode = ProtectionMode.WAITING,
            waitStartedElapsedMs = nowElapsedMs,
            disableUntilEpochMs = null,
        ))
    }

    fun cancel(): ProtectionSnapshot {
        val snapshot = loadSnapshot()
        check(snapshot.mode == ProtectionMode.WAITING || snapshot.mode == ProtectionMode.READY_TO_DISABLE) {
            "There is no deactivation request to cancel."
        }
        return persist(protectedSnapshot(snapshot))
    }

    fun remainingWaitMs(nowElapsedMs: Long): Long = remainingWaitMs(loadSnapshot(), nowElapsedMs)

    fun completeWait(nowElapsedMs: Long): ProtectionSnapshot {
        require(nowElapsedMs >= 0L) { "Elapsed time must be non-negative." }
        val snapshot = loadSnapshot()
        if (snapshot.mode != ProtectionMode.WAITING) return snapshot

        val started = snapshot.waitStartedElapsedMs
        if (started == null || started < 0L || nowElapsedMs < started) {
            // A missing or reset monotonic clock cannot unlock deactivation.
            return persist(snapshot.copy(waitStartedElapsedMs = nowElapsedMs))
        }
        if (remainingWaitMs(snapshot, nowElapsedMs) > 0L) return snapshot
        return persist(snapshot.copy(mode = ProtectionMode.READY_TO_DISABLE))
    }

    fun disableUntil(epochMs: Long, nowEpochMs: Long): ProtectionSnapshot {
        val snapshot = readySnapshot()
        require(epochMs > nowEpochMs) { "The reactivation date must be in the future." }
        return persist(snapshot.copy(
            mode = ProtectionMode.DISABLED_UNTIL,
            waitStartedElapsedMs = null,
            disableUntilEpochMs = epochMs,
        ))
    }

    fun disableManually(): ProtectionSnapshot = persist(readySnapshot().copy(
        mode = ProtectionMode.DISABLED_MANUAL,
        waitStartedElapsedMs = null,
        disableUntilEpochMs = null,
    ))

    fun reactivate(): ProtectionSnapshot = persist(protectedSnapshot(loadSnapshot()))

    private fun readySnapshot(): ProtectionSnapshot {
        val snapshot = loadSnapshot()
        check(snapshot.mode == ProtectionMode.READY_TO_DISABLE) {
            "The waiting period must finish before disabling protection."
        }
        return snapshot
    }

    private fun remainingWaitMs(snapshot: ProtectionSnapshot, nowElapsedMs: Long): Long {
        if (snapshot.mode != ProtectionMode.WAITING) return 0L
        val started = snapshot.waitStartedElapsedMs ?: return WAIT_DURATION_MS
        if (started < 0L || nowElapsedMs < started) return WAIT_DURATION_MS
        val elapsed = nowElapsedMs - started
        return (WAIT_DURATION_MS - elapsed).coerceAtLeast(0L)
    }

    private fun protectedSnapshot(snapshot: ProtectionSnapshot) = snapshot.copy(
        mode = ProtectionMode.PROTECTED,
        waitStartedElapsedMs = null,
        disableUntilEpochMs = null,
    )

    private fun persist(snapshot: ProtectionSnapshot): ProtectionSnapshot {
        saveSnapshot(snapshot)
        return snapshot
    }
}
