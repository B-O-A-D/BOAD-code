package com.ba.protector

import java.net.IDN
import java.net.URI

internal object BlocklistSource {
    fun domain(input: String): String? {
        val value = input.trim()
        if (value.isEmpty() || value.length > 2_048) return null
        val uri = runCatching { URI(if ("://" in value) value else "https://$value") }.getOrNull()
            ?: return null
        if (!uri.scheme.equals("http", ignoreCase = true) &&
            !uri.scheme.equals("https", ignoreCase = true)) return null
        val authority = uri.rawAuthority ?: return null
        if ('@' in authority || uri.port !in -1..65_535) return null
        val host = uri.host ?: authority
        val ascii = runCatching { IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES) }.getOrNull() ?: return null
        val domain = DomainBlocklistRepository.normalize(ascii)
        if (!DomainBlocklistRepository.isDomain(domain) || domain.none { it in 'a'..'z' }) return null
        val withoutWww = domain.removePrefix("www.")
        return if (DomainBlocklistRepository.isDomain(withoutWww) && withoutWww.any { it in 'a'..'z' }) {
            withoutWww
        } else domain
    }

    fun canRemove(snapshot: ProtectionSnapshot, now: Long, vpnActive: Boolean): Boolean =
        !vpnActive && when (snapshot.mode) {
            ProtectionMode.DISABLED_MANUAL -> true
            ProtectionMode.DISABLED_UNTIL -> snapshot.disableUntilEpochMs?.let { it > now } == true
            else -> false
        }
}
