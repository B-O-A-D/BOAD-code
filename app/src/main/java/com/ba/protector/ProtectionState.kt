package com.ba.protector

enum class ProtectionMode {
    SETUP_REQUIRED,
    PROTECTED,
    WAITING,
    READY_TO_DISABLE,
    DISABLED_UNTIL,
    DISABLED_MANUAL,
    PROTECTION_ERROR,
}

data class ProtectionSnapshot(
    val mode: ProtectionMode,
    val message: String,
    val waitStartedElapsedMs: Long?,
    val disableUntilEpochMs: Long?,
)
