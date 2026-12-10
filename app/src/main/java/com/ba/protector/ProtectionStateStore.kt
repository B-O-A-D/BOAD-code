package com.ba.protector

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

class ProtectionStateStore(
    private val context: Context,
    preferencesName: String = DEFAULT_PREFERENCES_NAME,
) {
    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    fun load(): ProtectionSnapshot {
        val storedMode = preferences.getString(KEY_MODE, null) ?: return initialSnapshot()
        val mode = runCatching { ProtectionMode.valueOf(storedMode) }.getOrNull()
            ?: return initialSnapshot()

        return ProtectionSnapshot(
            mode = mode,
            message = preferences.getString(KEY_MESSAGE, "") ?: "",
            waitStartedElapsedMs = preferences.getNullableLong(KEY_WAIT_STARTED),
            disableUntilEpochMs = preferences.getNullableLong(KEY_DISABLE_UNTIL),
        )
    }

    fun save(snapshot: ProtectionSnapshot) {
        preferences.edit()
            .putString(KEY_MODE, snapshot.mode.name)
            .putString(KEY_MESSAGE, snapshot.message)
            .putNullableLong(KEY_WAIT_STARTED, snapshot.waitStartedElapsedMs)
            .putNullableLong(KEY_DISABLE_UNTIL, snapshot.disableUntilEpochMs)
            .putString(KEY_BOOT_MARKER, BootMarker.current(context))
            .apply()
    }

    fun reconcileBoot(): ProtectionSnapshot {
        val saved = load()
        val reconciled = ProtectionLifecyclePolicy.reconcileBoot(
            saved, preferences.getString(KEY_BOOT_MARKER, null), BootMarker.current(context),
            SystemClock.elapsedRealtime(),
        )
        if (reconciled != saved) save(reconciled)
        return reconciled
    }

    fun updateMessage(message: String): Boolean {
        val normalized = message.trim()
        require(normalized.isNotEmpty()) { "Message must not be blank." }
        return preferences.edit().putString(KEY_MESSAGE, normalized).commit()
    }

    fun wasVpnAuthorizationRevoked(): Boolean = preferences.getBoolean("vpn_authorization_revoked", false)

    fun recordVpnAuthorizationRevoked() {
        preferences.edit().putBoolean("vpn_authorization_revoked", true).apply()
    }

    fun recordVpnEstablished() {
        preferences.edit().remove("vpn_authorization_revoked")
            .putLong("vpn_established_at_ms", System.currentTimeMillis()).apply()
    }

    fun lastVpnEstablishedAtMs(): Long = preferences.getLong("vpn_established_at_ms", 0L)

    fun hasNativeProfile(): Boolean = preferences.getBoolean("native_profile_ready", false)

    fun setNativeProfileReady(ready: Boolean) {
        preferences.edit().putBoolean("native_profile_ready", ready).apply()
    }

    fun safeSearchEnabled(): Boolean = preferences.getBoolean("safe_search", true)
    fun enableSafeSearch() { preferences.edit().putBoolean("safe_search", true).remove("safe_wait").commit() }
    fun requestSafeSearchDisable(protectionRunning: Boolean = BlockVpnService.isRunning) {
        if (!protectionRunning || load().mode in setOf(ProtectionMode.DISABLED_MANUAL, ProtectionMode.DISABLED_UNTIL,
                ProtectionMode.PROTECTION_ERROR, ProtectionMode.SETUP_REQUIRED)) {
            preferences.edit().putBoolean("safe_search", false).remove("safe_wait").commit()
            return
        }
        preferences.edit().putLong("safe_wait", SystemClock.elapsedRealtime())
            .putString("safe_boot", BootMarker.current(context)).commit()
    }
    fun cancelSafeSearchDisable() { preferences.edit().remove("safe_wait").commit() }
    fun safeSearchRemaining(): Long? {
        if (!preferences.contains("safe_wait")) return null
        val now = SystemClock.elapsedRealtime()
        val start = preferences.getLong("safe_wait", now)
        if (preferences.getString("safe_boot", null) != BootMarker.current(context) || now < start) {
            requestSafeSearchDisable()
            return WAIT_DURATION_MS
        }
        return (WAIT_DURATION_MS - (now - start)).coerceAtLeast(0)
    }
    fun confirmSafeSearchDisable() {
        check(safeSearchRemaining() == 0L)
        preferences.edit().putBoolean("safe_search", false).remove("safe_wait").commit()
    }

    private fun SharedPreferences.getNullableLong(key: String): Long? =
        if (contains(key)) getLong(key, 0L) else null

    private fun SharedPreferences.Editor.putNullableLong(key: String, value: Long?): SharedPreferences.Editor {
        return if (value == null) remove(key) else putLong(key, value)
    }

    private fun initialSnapshot() = ProtectionSnapshot(
        mode = ProtectionMode.SETUP_REQUIRED,
        message = "",
        waitStartedElapsedMs = null,
        disableUntilEpochMs = null,
    )

    private companion object {
        const val DEFAULT_PREFERENCES_NAME = "protection_state"
        const val KEY_MODE = "mode"
        const val KEY_MESSAGE = "message"
        const val KEY_WAIT_STARTED = "wait_started_elapsed_ms"
        const val KEY_DISABLE_UNTIL = "disable_until_epoch_ms"
        const val KEY_BOOT_MARKER = "boot_marker"
    }
}
