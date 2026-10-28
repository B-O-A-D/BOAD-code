package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class SafeSearchTest {
    private fun query(host: String, type: Int = 1): ByteArray {
        val header = byteArrayOf(0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0)
        val name = host.split('.').flatMap { listOf(it.length.toByte()) + it.toByteArray().toList() }.toByteArray()
        return header + name + byteArrayOf(0, 0, type.toByte(), 0, 1)
    }
    @Test fun googleGetsSafeVip() {
        val response = DnsPacketCodec.safeSearchResponse(query("www.google.com.br"))!!
        assertEquals(1, response[7].toInt())
        assertArrayEquals(byteArrayOf(216.toByte(), 239.toByte(), 38, 120), response.takeLast(4).toByteArray())
    }
    @Test fun unrelatedHostIsNotRewritten() {
        assertNull(DnsPacketCodec.safeSearchResponse(query("example.com")))
        assertNull(DnsPacketCodec.safeSearchResponse(query("www.google.com.evil.org")))
    }
    @Test fun ipv6DoesNotBypassVip() {
        assertEquals(0, DnsPacketCodec.safeSearchResponse(query("google.com", 28))!![7].toInt())
    }
}
