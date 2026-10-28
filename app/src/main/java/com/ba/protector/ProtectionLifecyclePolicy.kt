package com.ba.protector

object ProtectionLifecyclePolicy {
    fun shouldRestoreAfterBoot(snapshot: ProtectionSnapshot, nowEpochMs: Long): Boolean {
        if (snapshot.message.isBlank()) return false
        return when (snapshot.mode) {
            ProtectionMode.PROTECTED, ProtectionMode.WAITING,
            ProtectionMode.READY_TO_DISABLE, ProtectionMode.PROTECTION_ERROR -> true
            ProtectionMode.DISABLED_UNTIL -> shouldReactivate(snapshot, nowEpochMs)
            ProtectionMode.DISABLED_MANUAL, ProtectionMode.SETUP_REQUIRED -> false
        }
    }

    fun shouldReactivate(snapshot: ProtectionSnapshot, nowEpochMs: Long): Boolean =
        snapshot.mode == ProtectionMode.DISABLED_UNTIL &&
            snapshot.disableUntilEpochMs?.let { it <= nowEpochMs } == true

    fun reconcileBoot(
        snapshot: ProtectionSnapshot,
        savedBootMarker: String?,
        currentBootMarker: String,
        nowElapsedMs: Long,
    ): ProtectionSnapshot {
        if (snapshot.mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE) ||
            savedBootMarker == currentBootMarker) return snapshot
        return snapshot.copy(
            mode = ProtectionMode.WAITING,
            waitStartedElapsedMs = nowElapsedMs,
            disableUntilEpochMs = null,
        )
    }
}
