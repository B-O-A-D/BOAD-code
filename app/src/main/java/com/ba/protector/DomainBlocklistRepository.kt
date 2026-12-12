package com.ba.protector

import android.content.Context
import java.util.Locale

class DomainBlocklistRepository private constructor(private val domains: PackedDomainIndex) {
    constructor(source: String) : this(parse(source.lineSequence()))
    constructor(context: Context) : this(context.resources.openRawResource(R.raw.adult_domains)
        .bufferedReader().use { parse(it.lineSequence()) })

    fun isEmpty(): Boolean = domains.size == 0

    fun blockedDomains(): Set<String> = domains.toSet()

    fun shouldBlock(host: String): Boolean {
        var candidate = normalize(host)
        if (!isDomain(candidate)) return false
        while (true) {
            if (domains.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    internal companion object {
        private val separator = Regex("\\s+")

        fun fromEntries(entries: Collection<String>): DomainBlocklistRepository =
            DomainBlocklistRepository(parse(entries.asSequence().flatMap { it.lineSequence() }))

        private fun parse(lines: Sequence<String>): PackedDomainIndex = PackedDomainIndex.fromDomains(
            lines.flatMap { line ->
                val fields = line.substringBefore('#').trim().split(separator)
                val hosts = if (fields.firstOrNull() in setOf("0.0.0.0", "127.0.0.1", "::")) fields.drop(1) else fields
                hosts.asSequence().map(::normalize).filter(::isDomain)
            },
        )

        fun normalize(host: String) = host.trim().trimEnd('.').lowercase(Locale.ROOT)

        fun isDomain(host: String): Boolean = host.length <= 253 && host.contains('.') &&
            host.split('.').all { label ->
                label.isNotEmpty() && label.length <= 63 && label.first() != '-' && label.last() != '-' &&
                    label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
            }
    }
}
