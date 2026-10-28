package com.ba.protector

import org.junit.Assert.*
import org.junit.Test

class DnsPacketCodecTest {
    private val query = byteArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0,
        5, 97, 100, 117, 108, 116, 7, 101, 120, 97, 109, 112, 108, 101, 0, 0, 1, 0, 1)

    @Test fun readsQuestionAndCreatesNxDomain() {
        assertEquals("adult.example", DnsPacketCodec.questionHost(query))
        val response = DnsPacketCodec.errorResponse(query, 3)!!
        assertEquals(0x12, response[0].toInt())
        assertEquals(0x34, response[1].toInt())
        assertEquals(0x81, response[2].toInt() and 255)
        assertEquals(0x83, response[3].toInt() and 255)
        assertArrayEquals(query.copyOfRange(12, query.size), response.copyOfRange(12, response.size))
        assertEquals(0, response[7].toInt())
    }

    @Test fun rejectsMalformedOrCompressedQuestions() {
        assertNull(DnsPacketCodec.questionHost(query.copyOf(16)))
        assertNull(DnsPacketCodec.questionHost(query.copyOf().also { it[12] = 0xc0.toByte() }))
        assertNull(DnsPacketCodec.questionHost(query.copyOf().also { it[5] = 2 }))
        assertNull(DnsPacketCodec.questionHost(query.copyOf().also { it[2] = 0x81.toByte() }))
    }

    @Test fun parsesIpv4UdpAndSwapsEndpointsForReply() {
        val packet = byteArrayOf(0x45, 0, 0, 59, 0, 0, 0, 0, 64, 17, 0, 0,
            10, 111, 0, 1, 10, 111, 0, 2, 0x7d, 0, 0, 53, 0, 39, 0, 0) + query
        val parsed = DnsPacketCodec.parseIpv4Udp(packet, packet.size)!!
        assertArrayEquals(query, parsed.payload)
        val reply = DnsPacketCodec.replyIpv4Udp(parsed, DnsPacketCodec.errorResponse(query, 3)!!)
        assertArrayEquals(byteArrayOf(10, 111, 0, 2, 10, 111, 0, 1), reply.copyOfRange(12, 20))
        assertArrayEquals(byteArrayOf(0, 53, 0x7d, 0), reply.copyOfRange(20, 24))
        assertEquals(59, reply.size)
        assertNull(DnsPacketCodec.parseIpv4Udp(packet, 20))
        assertNull(DnsPacketCodec.parseIpv4Udp(packet.copyOf().also { it[6] = 0x20 }, packet.size))
    }
}
