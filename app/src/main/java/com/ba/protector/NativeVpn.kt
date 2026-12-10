package com.ba.protector

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Ikev2VpnProfile
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.net.VpnManager
import android.net.VpnProfileState
import android.os.Build
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout

/** The platform owns the session. Activity and app process lifetimes do not own the tunnel. */
internal class NativeVpn(private val context: Context) {
    val supported: Boolean
        get() = Build.VERSION.SDK_INT >= 33 &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_IPSEC_TUNNELS)

    private fun manager(): VpnManager = checkNotNull(context.getSystemService(VpnManager::class.java))

    private fun profileState(): VpnProfileState? = if (supported) runCatching {
        manager().provisionedVpnProfileState
    }.getOrNull() else null

    fun state(): NativeState = when (profileState()?.state) {
        VpnProfileState.STATE_CONNECTED -> NativeState.CONNECTED
        VpnProfileState.STATE_CONNECTING -> NativeState.CONNECTING
        VpnProfileState.STATE_FAILED -> NativeState.FAILED
        else -> NativeState.DISCONNECTED
    }

    fun alwaysOn(): Boolean = profileState()?.isAlwaysOn == true
    fun lockdownActive(): Boolean = profileState()?.isLockdownEnabled == true

    fun provision(host: String, user: String, password: String): Intent? {
        check(supported)
        val server = host.trim().trimEnd('.')
        require(server.contains('.') && server.matches(Regex("[a-zA-Z0-9.-]+")))
        require(user.isNotBlank() && password.isNotBlank())
        // A null custom CA asks Android to verify the server using its standard trust store.
        val profile = Ikev2VpnProfile.Builder(server, user.trim())
            .setAuthUsernamePassword(user.trim(), password, null)
            .setRequiresInternetValidation(true)
            .setMetered(false)
            .build()
        return manager().provisionVpnProfile(profile)
    }

    fun start() {
        check(supported)
        check(!lockdownActive()) { "Lockdown is incompatible with split DNS routing." }
        manager().startProvisionedVpnProfileSession()
    }

    fun stop() {
        if (supported) manager().stopProvisionedVpnProfile()
    }

    fun network(): NativeNetwork {
        val profile = profileState() ?: return NativeNetwork.PENDING
        if (profile.isLockdownEnabled) return NativeNetwork.INCOMPATIBLE
        if (profile.state != VpnProfileState.STATE_CONNECTED) return NativeNetwork.PENDING
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return NativeNetwork.PENDING
        val network = connectivity.activeNetwork ?: return NativeNetwork.PENDING
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return NativeNetwork.PENDING
        if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return NativeNetwork.PENDING
        val link = connectivity.getLinkProperties(network) ?: return NativeNetwork.PENDING
        val resolvers = link.dnsServers.toSet()
        val local = link.linkAddresses.map { it.address }.toSet()
        val routes = link.routes.filterNot { route ->
            val address = route.destination.address
            route.type == RouteInfo.RTN_UNICAST && !route.hasGateway() &&
                (address in local || address.isLinkLocalAddress) && address !in resolvers
        }
        val routeShapes = routes.map { route ->
            val address = route.destination.address
            NativeRoute(address.address.size * 8, route.destination.prefixLength,
                route.type == RouteInfo.RTN_UNICAST, address in resolvers)
        }
        if (NativeVpnPolicy.hasIncompatibleRoute(routeShapes)) return NativeNetwork.INCOMPATIBLE
        if (resolvers.map { it.address.size }.toSet() != setOf(4, 16) || link.isPrivateDnsActive) {
            return NativeNetwork.PENDING
        }
        val splitDns = NativeVpnPolicy.acceptsRoutes(routeShapes) && resolvers.all { dns ->
            routes.any { it.destination.address == dns && it.destination.prefixLength == dns.address.size * 8 }
        }
        return if (splitDns && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
            NativeNetwork.VALIDATED
        } else NativeNetwork.PENDING
    }

    fun requestCredentials(activity: Activity, onSubmit: (String, String, String) -> Unit) {
        val form = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val inset = (24 * resources.displayMetrics.density).toInt()
            setPadding(inset, 0, inset, 0)
        }
        fun field(label: Int, type: Int): EditText = EditText(activity).apply {
            setHint(label)
            inputType = type
            isSaveEnabled = false
            form.addView(this)
        }
        val host = field(R.string.native_vpn_server, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val user = field(R.string.native_vpn_user, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val password = field(R.string.native_vpn_password, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        AlertDialog.Builder(activity).setTitle(R.string.native_vpn_title).setView(form)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.native_vpn_connect) { _, _ ->
                onSubmit(host.text.toString(), user.text.toString(), password.text.toString())
            }.show()
    }
}
