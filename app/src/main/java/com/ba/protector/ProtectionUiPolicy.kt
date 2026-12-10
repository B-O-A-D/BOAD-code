package com.ba.protector

import java.util.Locale

object ProtectionUiPolicy {
    fun visibleMode(mode: ProtectionMode, vpnRunning: Boolean, alwaysOn: Boolean = false): ProtectionMode =
        when (mode) {
            ProtectionMode.PROTECTED, ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE -> when {
                !vpnRunning -> ProtectionMode.PROTECTION_ERROR
                alwaysOn -> ProtectionMode.PROTECTED
                else -> mode
            }
            else -> mode
        }

    fun countdown(remainingMs: Long): String {
        val milliseconds = remainingMs.coerceAtLeast(0L)
        val seconds = milliseconds / 1000L + if (milliseconds % 1000L > 0L) 1L else 0L
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L)
    }
}
