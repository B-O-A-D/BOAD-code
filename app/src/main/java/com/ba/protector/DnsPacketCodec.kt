package com.ba.protector

/** Minimal IPv4/UDP DNS codec. Unsupported packets are rejected, never forwarded as arbitrary traffic. */
internal object DnsPacketCodec {
    data class UdpQuery(val sourceIp: ByteArray, val destinationIp: ByteArray, val sourcePort: Int, val payload: ByteArray)

    fun questionHost(dns: ByteArray): String? {
        if (dns.size < 12 || dns[2].toInt() and 0xf8 != 0 || u16(dns, 4) != 1) return null
        var offset = 12
        val labels = mutableListOf<String>()
        while (offset < dns.size) {
            val length = dns[offset++].toInt() and 255
            if (length == 0) {
                if (labels.isEmpty() || offset + 4 > dns.size) return null
                return labels.joinToString(".").takeIf { it.length <= 253 }
            }
            if (length > 63 || offset + length > dns.size) return null
            val label = dns.copyOfRange(offset, offset + length)
            if (label.any { (it.toInt() and 255) !in 33..126 || it == '.'.code.toByte() }) return null
            labels.add(String(label, Charsets.US_ASCII))
            offset += length
        }
        return null
    }

    fun errorResponse(query: ByteArray, rcode: Int): ByteArray? {
        if (questionHost(query) == null) return null
        var end = 12
        while (query[end].toInt() != 0) end += (query[end].toInt() and 255) + 1
        end += 5
        return query.copyOf(end).also {
            it[2] = (0x80 or (query[2].toInt() and 1)).toByte()
            it[3] = (0x80 or (rcode and 15)).toByte()
            for (index in 6..11) it[index] = 0
        }
    }

    fun safeSearchResponse(query: ByteArray): ByteArray? {
        val host = questionHost(query)?.lowercase()?.trimEnd('.') ?: return null
        if (host !in setOf("google.com", "www.google.com", "google.com.br", "www.google.com.br",
                "google.pt", "www.google.pt")) return null
        val base = errorResponse(query, 0) ?: return null
        val type = u16(base, base.size - 4)
        if (type != 1) return base // No AAAA/HTTPS answer that could bypass the enforced IPv4 VIP.
        return (base + byteArrayOf(0xc0.toByte(), 12, 0, 1, 0, 1, 0, 0, 0, 30, 0, 4,
            216.toByte(), 239.toByte(), 38, 120)).also { it[7] = 1 }
    }

    fun parseIpv4Udp(packet: ByteArray, length: Int): UdpQuery? {
        if (length < 28 || length > packet.size || packet[0].toInt() ushr 4 != 4) return null
        val headerLength = (packet[0].toInt() and 15) * 4
        if (headerLength < 20 || headerLength + 8 > length || packet[9].toInt() != 17) return null
        if (u16(packet, 6) and 0x3fff != 0) return null
        val totalLength = u16(packet, 2)
        val udpLength = u16(packet, headerLength + 4)
        if (totalLength > length || udpLength < 8 || headerLength + udpLength != totalLength) return null
        if (u16(packet, headerLength + 2) != 53) return null
        return UdpQuery(packet.copyOfRange(12, 16), packet.copyOfRange(16, 20), u16(packet, headerLength),
            packet.copyOfRange(headerLength + 8, totalLength))
    }

    fun replyIpv4Udp(query: UdpQuery, dns: ByteArray): ByteArray {
        require(dns.size <= 65507)
        val packet = ByteArray(28 + dns.size)
        packet[0] = 0x45
        put16(packet, 2, packet.size)
        packet[8] = 64
        packet[9] = 17
        query.destinationIp.copyInto(packet, 12)
        query.sourceIp.copyInto(packet, 16)
        put16(packet, 20, 53)
        put16(packet, 22, query.sourcePort)
        put16(packet, 24, dns.size + 8)
        dns.copyInto(packet, 28)
        var sum = 0
        for (index in 0 until 20 step 2) sum += u16(packet, index)
        while (sum ushr 16 != 0) sum = (sum and 65535) + (sum ushr 16)
        put16(packet, 10, sum.inv() and 65535)
        // IPv4 permits a zero UDP checksum.
        return packet
    }

    private fun u16(bytes: ByteArray, offset: Int) = ((bytes[offset].toInt() and 255) shl 8) or (bytes[offset + 1].toInt() and 255)
    private fun put16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value ushr 8).toByte()
        bytes[offset + 1] = value.toByte()
    }
}
