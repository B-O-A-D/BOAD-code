package com.ba.protector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores protection after boot or an app update, when the saved choice requires it. */
class ProtectionBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) return

        val store = ProtectionStateStore(context)
        val snapshot = store.reconcileBoot()
        if (BuildConfig.NATIVE_VPN_PILOT) {
            val native = NativeVpn(context)
            if (store.hasNativeProfile() && !native.alwaysOn() && native.state() == NativeState.DISCONNECTED &&
                ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) {
                runCatching { native.start() }
            }
            return
        }
        if (store.wasVpnAuthorizationRevoked() ||
            !ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis()) ||
            BlockVpnService.isRunning) return

        try {
            BlockVpnService.startProtection(context)
        } catch (_: RuntimeException) {
            store.save(snapshot.copy(mode = ProtectionMode.PROTECTION_ERROR))
        }
    }
}
