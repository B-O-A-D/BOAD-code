package com.ba.protector

import java.io.Closeable
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit.SECONDS

internal class DnsQueryDispatcher(
    private val shouldBlock: (String) -> Boolean,
    private val forward: (ByteArray) -> ByteArray?,
    private val send: (DnsPacketCodec.UdpQuery, ByteArray) -> Unit,
) : Closeable {
    private val upstream = ThreadPoolExecutor(
        6, 6, 30, SECONDS, ArrayBlockingQueue(12),
        { work -> Thread(work, "vpn-upstream-dns") },
    ).apply { allowCoreThreadTimeOut(true) }

    fun handle(query: DnsPacketCodec.UdpQuery, safeSearchEnabled: Boolean) {
        val payload = query.payload
        val host = DnsPacketCodec.questionHost(payload) ?: return
        val local = when {
            shouldBlock(host) -> DnsPacketCodec.errorResponse(payload, 3)
            safeSearchEnabled -> DnsPacketCodec.safeSearchResponse(payload)
            else -> null
        }
        if (local != null) {
            send(query, local)
            return
        }

        try {
            upstream.execute {
                try {
                    (forward(payload) ?: DnsPacketCodec.errorResponse(payload, 2))?.let { send(query, it) }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        } catch (_: RejectedExecutionException) {
            // Keep the tunnel responsive when the upstream queue is full.
            if (!upstream.isShutdown) DnsPacketCodec.errorResponse(payload, 2)?.let { send(query, it) }
        }
    }

    override fun close() {
        upstream.shutdownNow()
    }
}
