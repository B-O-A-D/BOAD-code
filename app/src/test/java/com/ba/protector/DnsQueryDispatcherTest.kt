package com.ba.protector

import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsQueryDispatcherTest {
    @Test fun slowUpstreamDoesNotDelayOtherQueriesOrLocalFiltering() {
        val slowStarted = CountDownLatch(1)
        val releaseSlow = CountDownLatch(1)
        val replies = LinkedBlockingQueue<Pair<Int, Int>>()
        DnsQueryDispatcher(
            shouldBlock = { it == "adult.example" },
            forward = { query ->
                if (DnsPacketCodec.questionHost(query) == "slow.example") {
                    slowStarted.countDown()
                    releaseSlow.await(10, SECONDS)
                    null
                } else {
                    check(DnsPacketCodec.questionHost(query) == "fast.example")
                    DnsPacketCodec.errorResponse(query, 0)
                }
            },
            send = { query, response -> replies.add(query.sourcePort to (response[3].toInt() and 15)) },
        ).use { dispatcher ->
            try {
                dispatcher.handle(query("slow.example", 1), safeSearchEnabled = true)
                assertTrue(slowStarted.await(2, SECONDS))

                dispatcher.handle(query("adult.example", 2), safeSearchEnabled = true)
                dispatcher.handle(query("www.google.com", 3), safeSearchEnabled = true)
                dispatcher.handle(query("fast.example", 4), safeSearchEnabled = true)

                assertEquals(2 to 3, replies.poll(2, SECONDS))
                assertEquals(3 to 0, replies.poll(2, SECONDS))
                assertEquals(4 to 0, replies.poll(2, SECONDS))

                releaseSlow.countDown()
                assertEquals(1 to 2, replies.poll(2, SECONDS))
            } finally {
                releaseSlow.countDown()
            }
        }
    }

    @Test fun googleUsesTheUpstreamWhenSafeSearchIsOff() {
        val replies = LinkedBlockingQueue<ByteArray>()
        DnsQueryDispatcher(
            shouldBlock = { false },
            forward = { query -> DnsPacketCodec.errorResponse(query, 3) },
            send = { _, response -> replies.add(response) },
        ).use { dispatcher ->
            dispatcher.handle(query("www.google.com", 1), safeSearchEnabled = false)
            assertEquals(3, replies.poll(2, SECONDS)!![3].toInt() and 15)
        }
    }

    private fun query(host: String, sourcePort: Int): DnsPacketCodec.UdpQuery {
        val payload = byteArrayOf(0, sourcePort.toByte(), 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) +
            host.split('.').fold(byteArrayOf()) { wire, label ->
                wire + label.length.toByte() + label.toByteArray(Charsets.US_ASCII)
            } + byteArrayOf(0, 0, 1, 0, 1)
        return DnsPacketCodec.UdpQuery(byteArrayOf(10, 111, 0, 1), byteArrayOf(10, 111, 0, 2), sourcePort, payload)
    }
}
