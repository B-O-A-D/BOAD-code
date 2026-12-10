package com.ba.protector

internal enum class NativeState { DISCONNECTED, CONNECTING, CONNECTED, FAILED }
internal enum class NativeActivation { WAIT, ACTIVE, FAILED }
internal enum class NativeNetwork { PENDING, VALIDATED, INCOMPATIBLE }

internal data class NativeRoute(
    val addressBits: Int,
    val prefix: Int,
    val unicast: Boolean,
    val resolver: Boolean,
)

internal object NativeVpnPolicy {
    fun activation(state: NativeState, dnsReady: Boolean, elapsedMs: Long,
        incompatibleRouting: Boolean = false): NativeActivation = when {
        incompatibleRouting -> NativeActivation.FAILED
        state == NativeState.CONNECTED && dnsReady -> NativeActivation.ACTIVE
        state == NativeState.FAILED || elapsedMs >= 30_000 -> NativeActivation.FAILED
        else -> NativeActivation.WAIT
    }

    fun acceptsRoutes(routes: List<NativeRoute>): Boolean =
        routes.all { it.unicast && it.prefix == it.addressBits && it.resolver } &&
            routes.map { it.addressBits }.toSet() == setOf(32, 128)

    fun hasIncompatibleRoute(routes: List<NativeRoute>): Boolean =
        routes.any { it.prefix == 0 || (it.unicast && (!it.resolver || it.prefix != it.addressBits)) }
}
