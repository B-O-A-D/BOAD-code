package com.ba.protector

import java.nio.charset.StandardCharsets

/** Sorted ASCII domains in one byte array, with an offset for each entry. */
internal class PackedDomainIndex private constructor(
    private val bytes: ByteArray,
    private val starts: IntArray,
) {
    val size: Int get() = starts.size
    val byteSize: Int get() = bytes.size + starts.size * Int.SIZE_BYTES

    fun contains(domain: String): Boolean {
        var low = 0
        var high = starts.lastIndex
        while (low <= high) {
            val middle = (low + high) ushr 1
            val comparison = compare(domain, starts[middle])
            when {
                comparison < 0 -> high = middle - 1
                comparison > 0 -> low = middle + 1
                else -> return true
            }
        }
        return false
    }

    fun toSet(): Set<String> = starts.mapTo(HashSet(starts.size)) { start ->
        var end = start
        while (bytes[end] != '\n'.code.toByte()) end++
        String(bytes, start, end - start, StandardCharsets.US_ASCII)
    }

    private fun compare(domain: String, start: Int): Int {
        var position = start
        var index = 0
        while (index < domain.length && bytes[position] != '\n'.code.toByte()) {
            val difference = domain[index].code - (bytes[position].toInt() and 0xff)
            if (difference != 0) return difference
            position++
            index++
        }
        return when {
            index == domain.length && bytes[position] == '\n'.code.toByte() -> 0
            index == domain.length -> -1
            else -> 1
        }
    }

    companion object {
        fun fromDomains(domains: Sequence<String>): PackedDomainIndex {
            val sorted = domains.toMutableList().apply { sort() }
            var previous: String? = null
            var uniqueCount = 0
            var byteCount = 0
            for (domain in sorted) {
                if (domain == previous) continue
                uniqueCount++
                byteCount += domain.length + 1
                previous = domain
            }
            val bytes = ByteArray(byteCount)
            val starts = IntArray(uniqueCount)
            previous = null
            var position = 0
            var index = 0
            for (domain in sorted) {
                if (domain == previous) continue
                starts[index++] = position
                for (character in domain) bytes[position++] = character.code.toByte()
                bytes[position++] = '\n'.code.toByte()
                previous = domain
            }
            return PackedDomainIndex(bytes, starts)
        }
    }
}
