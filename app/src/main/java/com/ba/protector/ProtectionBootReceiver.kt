package com.ba.protector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.util.Log

/** Restores protection after boot or an app update, when the saved choice requires it. */
class ProtectionBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val application = context.applicationContext
        val store = ProtectionStateStore(application)
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            restoreIfNeeded(application, store)
            return
        }

        val pending = goAsync()
        val handler = Handler(Looper.getMainLooper())
        ProtectionUpdateRecovery.run(
            tryRestore = { restoreIfNeeded(application, store) },
            schedule = { delay, retry -> handler.postDelayed({ retry() }, delay) },
            finish = { pending.finish() },
        )
    }

    // A request to start the service can return before the tunnel actually comes up.
    private fun restoreIfNeeded(context: Context, store: ProtectionStateStore): Boolean {
        try {
            val snapshot = store.reconcileBoot()
            if (BlockVpnService.isRunning || store.wasVpnAuthorizationRevoked() ||
                !ProtectionLifecyclePolicy.shouldRestoreAfterBoot(snapshot, System.currentTimeMillis())) return true
            if (!BlockVpnService.isStarting && VpnService.prepare(context) == null) {
                BlockVpnService.startProtection(context, automatic = true)
            }
        } catch (failure: RuntimeException) {
            Log.w("BoadVpn", "Unable to restore VPN from the system broadcast", failure)
        }
        return false
    }
}
