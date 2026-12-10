package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class NativeVpnPolicyTest {
    @Test fun `a tunnel negotiating on the new network is not torn down early`() {
        assertEquals(NativeActivation.WAIT, NativeVpnPolicy.activation(NativeState.CONNECTING, false, 29_999))
    }

    @Test fun `a disconnected tunnel never presents protection as active`() {
        assertEquals(NativeActivation.FAILED, NativeVpnPolicy.activation(NativeState.FAILED, false, 0))
        assertEquals(NativeActivation.FAILED, NativeVpnPolicy.activation(NativeState.CONNECTING, false, 30_000))
    }

    @Test fun `a system tunnel without private DNS routes must not be marked protected`() {
        assertEquals(NativeActivation.WAIT, NativeVpnPolicy.activation(NativeState.CONNECTED, false, 1000))
        assertEquals(NativeActivation.FAILED, NativeVpnPolicy.activation(NativeState.CONNECTED, false, 30_000))
        assertEquals(NativeActivation.ACTIVE, NativeVpnPolicy.activation(NativeState.CONNECTED, true, 30_000))
    }

    @Test fun `a default route or blocked address family can interfere with mobile internet`() {
        val split = listOf(NativeRoute(32, 32, true, true), NativeRoute(128, 128, true, true))
        assertTrue(NativeVpnPolicy.acceptsRoutes(split))
        assertFalse(NativeVpnPolicy.acceptsRoutes(split.take(1)))
        assertFalse(NativeVpnPolicy.acceptsRoutes(split + NativeRoute(128, 0, false, false)))
        assertFalse(NativeVpnPolicy.acceptsRoutes(split + NativeRoute(32, 0, true, false)))
        assertFalse(NativeVpnPolicy.acceptsRoutes(split + NativeRoute(32, 32, true, false)))
        assertFalse(NativeVpnPolicy.acceptsRoutes(split + NativeRoute(32, 32, false, true)))
    }

    @Test fun `an incompatible VPN must be dropped immediately to give internet back`() {
        val fullTunnel = listOf(NativeRoute(32, 1, true, false), NativeRoute(32, 1, true, false))
        val incompatible = NativeVpnPolicy.hasIncompatibleRoute(fullTunnel)
        assertEquals(NativeActivation.FAILED,
            NativeVpnPolicy.activation(NativeState.CONNECTED, false, 0, incompatibleRouting = incompatible))
        assertFalse(NativeVpnPolicy.hasIncompatibleRoute(listOf(NativeRoute(32, 32, false, true))))
    }
}
