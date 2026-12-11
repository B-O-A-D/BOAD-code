package com.ba.protector

import android.annotation.TargetApi
import android.net.ConnectivityManager
import android.net.DnsResolver
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.SystemClock
import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit.MILLISECONDS

/** Uses the physical network's resolver, keeping upstream lookups out of the local tunnel. */
internal class DnsNetworkResolver(private val vpn: VpnService) : Closeable {
    private val connectivity = vpn.getSystemService(ConnectivityManager::class.java)
    @Volatile private var preferredNetwork: Network? = null
    private var registered = false
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            preferredNetwork = network
        }

        override fun onLost(network: Network) {
            if (preferredNetwork == network) preferredNetwork = null
        }
    }

    fun start(handler: Handler) {
        if (Build.VERSION.SDK_INT >= 31) {
            val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            connectivity.registerBestMatchingNetworkCallback(request, callback, handler)
            registered = true
        }
    }

    fun resolve(query: ByteArray): ByteArray? {
        val network = currentNetwork() ?: return null
        val deadline = SystemClock.elapsedRealtime() + QUERY_TIMEOUT_MS
        val response = queryOn(network, query, deadline)
        if (response != null || SystemClock.elapsedRealtime() >= deadline) return response
        val next = currentNetwork()
        return if (next != null && next != network) queryOn(next, query, deadline) else null
    }

    @Suppress("DEPRECATION") // Also used before the passive best-network callback is available.
    private fun currentNetwork(): Network? {
        val active = connectivity.activeNetwork
        val activeCapabilities = active?.let(connectivity::getNetworkCapabilities)
        if (isPhysicalInternet(activeCapabilities)) return active
        preferredNetwork?.let { return it }

        // The app's default can be our own VPN. The legacy NetworkInfo API reports its underlying type.
        val activeType = connectivity.activeNetworkInfo?.type
        return connectivity.allNetworks.mapNotNull { network ->
            val capabilities = connectivity.getNetworkCapabilities(network)
            if (isPhysicalInternet(capabilities)) network to checkNotNull(capabilities) else null
        }.maxWithOrNull(compareBy(
            { (network, _) -> activeType != null && connectivity.getNetworkInfo(network)?.type == activeType },
            { (_, capabilities) -> capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) },
            { (_, capabilities) -> capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) },
        ))?.first
    }

    private fun isPhysicalInternet(capabilities: NetworkCapabilities?): Boolean = capabilities != null &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
        !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

    private fun queryOn(network: Network, query: ByteArray, deadline: Long): ByteArray? =
        if (Build.VERSION.SDK_INT >= 29) platformQuery(network, query, deadline) else legacyQuery(network, query, deadline)

    @TargetApi(29)
    private fun platformQuery(network: Network, query: ByteArray, deadline: Long): ByteArray? {
        val remaining = deadline - SystemClock.elapsedRealtime()
        if (remaining <= 0L) return null
        val resultReady = CountDownLatch(1)
        val cancellation = CancellationSignal()
        var response: ByteArray? = null
        try {
            DnsResolver.getInstance().rawQuery(network, query, DnsResolver.FLAG_EMPTY, DIRECT_EXECUTOR, cancellation,
                object : DnsResolver.Callback<ByteArray> {
                    override fun onAnswer(answer: ByteArray, rcode: Int) {
                        response = answer
                        resultReady.countDown()
                    }

                    override fun onError(error: DnsResolver.DnsException) {
                        resultReady.countDown()
                    }
                },
            )
            if (!resultReady.await(remaining, MILLISECONDS)) return null
            // Android can return a cached answer. Return it with the local client's transaction ID.
            return response?.takeIf(::isDnsAnswer)?.also { query.copyInto(it, endIndex = 2) }
        } finally {
            if (resultReady.count != 0L) cancellation.cancel()
        }
    }

    private fun legacyQuery(network: Network, query: ByteArray, deadline: Long): ByteArray? {
        val servers = connectivity.getLinkProperties(network)?.dnsServers.orEmpty()
        for (server in servers) {
            val timeout = (deadline - SystemClock.elapsedRealtime()).coerceAtMost(SERVER_TIMEOUT_MS)
            if (timeout <= 0L || Thread.currentThread().isInterrupted) return null
            val answer = try {
                DatagramSocket().use { socket ->
                    if (!vpn.protect(socket)) return null
                    network.bindSocket(socket)
                    socket.soTimeout = timeout.toInt()
                    socket.connect(InetSocketAddress(server, DNS_PORT))
                    socket.send(DatagramPacket(query, query.size))
                    val packet = DatagramPacket(ByteArray(65507), 65507)
                    socket.receive(packet)
                    packet.data.copyOf(packet.length)
                }
            } catch (_: IOException) {
                continue
            }
            if (isDnsAnswer(answer) && answer[0] == query[0] && answer[1] == query[1]) {
                val rcode = answer[3].toInt() and 15
                if (rcode != 2 && rcode != 5) return answer
            }
        }
        return null
    }

    override fun close() {
        if (registered) {
            connectivity.unregisterNetworkCallback(callback)
            registered = false
        }
    }

    private companion object {
        const val DNS_PORT = 53
        const val QUERY_TIMEOUT_MS = 3_000L
        const val SERVER_TIMEOUT_MS = 1_500L
        val DIRECT_EXECUTOR = Executor { work -> work.run() }

        fun isDnsAnswer(packet: ByteArray) = packet.size >= 12 && packet[2].toInt() and 0x80 != 0
    }
}
