package com.ba.protector

import android.app.ApplicationExitInfo

enum class VpnStartOrigin { MANUAL, RESTORE, SYSTEM_ALWAYS_ON }

object ProtectionLifecyclePolicy {
    fun shouldRecoverFromProcessExit(reason: Int): Boolean = when (reason) {
        ApplicationExitInfo.REASON_LOW_MEMORY,
        ApplicationExitInfo.REASON_CRASH,
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_SIGNALED,
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> true
        else -> false
    }

    fun canStartVpn(
        snapshot: ProtectionSnapshot,
        nowEpochMs: Long,
        origin: VpnStartOrigin,
        previouslyRevoked: Boolean,
        hasVpnAuthorization: () -> Boolean,
    ): Boolean {
        if (snapshot.message.isBlank()) return false
        val shouldStart = when (origin) {
            VpnStartOrigin.MANUAL -> true
            VpnStartOrigin.RESTORE -> !previouslyRevoked && shouldRestoreAfterBoot(snapshot, nowEpochMs)
            VpnStartOrigin.SYSTEM_ALWAYS_ON -> shouldRestoreAfterBoot(snapshot, nowEpochMs)
        }
        // VpnService.prepare() can replace the current VPN. Check saved intent first.
        return shouldStart && hasVpnAuthorization()
    }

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
