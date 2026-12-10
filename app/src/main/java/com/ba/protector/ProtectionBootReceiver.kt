package com.ba.protector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log

/** Restores protection after boot or an app update, when the saved choice requires it. */
class ProtectionBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) return

        val store = ProtectionStateStore(context)
        val snapshot = store.reconcileBoot()
        if (BlockVpnService.isRunning) return
        try {
            val shouldStart = ProtectionLifecyclePolicy.canStartVpn(
                snapshot, System.currentTimeMillis(), VpnStartOrigin.RESTORE,
                store.wasVpnAuthorizationRevoked(),
            ) { VpnService.prepare(context) == null }
            if (shouldStart) BlockVpnService.startProtection(context, automatic = true)
        } catch (failure: RuntimeException) {
            Log.w("BoadVpn", "Unable to start VPN from boot receiver", failure)
        }
    }
}
