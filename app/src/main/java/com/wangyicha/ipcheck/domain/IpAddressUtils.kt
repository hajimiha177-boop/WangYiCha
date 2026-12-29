package com.wangyicha.ipcheck.domain

object IpAddressUtils {
    private val ipv4Regex =
        Regex("""\b(?:(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\b""")
    private val ipv6Regex =
        Regex("""\b(?:[0-9a-fA-F]{1,4}:){2,7}[0-9a-fA-F]{1,4}\b""")

    fun extractIpv4(text: String): String? = ipv4Regex.find(text)?.value

    fun extractIp(text: String): String? {
        extractIpv4(text)?.let { return it }
        val v6 = ipv6Regex.find(text)?.value
        return if (v6 != null && v6.contains(":")) v6 else null
    }

    fun familyOf(ip: String): IpFamily = when {
        isIpv4(ip) -> IpFamily.IPV4
        isIpv6(ip) -> IpFamily.IPV6
        else -> IpFamily.UNKNOWN
    }

    fun isIpv4(ip: String): Boolean = ipv4Regex.matches(ip.trim())

    fun isIpv6(ip: String): Boolean {
        val value = ip.trim()
        if (!value.contains(":")) return false
        return try {
            java.net.InetAddress.getByName(value) is java.net.Inet6Address
        } catch (_: Exception) {
            ipv6Regex.matches(value)
        }
    }

    fun isPrivateOrLocal(ip: String): Boolean {
        val value = ip.trim()
        if (isIpv4(value)) {
            val p = value.split(".").map { it.toInt() }
            val a = p[0]
            val b = p[1]
            return a == 10 ||
                a == 127 ||
                a == 0 ||
                (a == 192 && b == 168) ||
                (a == 172 && b in 16..31) ||
                (a == 169 && b == 254) ||
                (a == 100 && b in 64..127)
        }
        val lower = value.lowercase()
        return lower == "::1" ||
            lower.startsWith("fc") ||
            lower.startsWith("fd") ||
            lower.startsWith("fe80:")
    }

    fun sameIpv4Prefix24(a: String?, b: String?): Boolean {
        if (a == null || b == null || !isIpv4(a) || !isIpv4(b)) return false
        return a.substringBeforeLast(".") == b.substringBeforeLast(".")
    }

    fun normalizeIp(ip: String?): String? {
        val value = ip?.trim()?.trim('[', ']') ?: return null
        if (value.isEmpty()) return null
        return value
    }

    fun looksLikeDomain(input: String): Boolean {
        val value = input.trim()
        if (value.isEmpty() || value.contains(" ")) return false
        if (isIpv4(value) || isIpv6(value)) return false
        return value.contains(".") && value.any { it.isLetter() }
    }

    fun isQueryableTarget(input: String): Boolean {
        val value = input.trim()
        return isIpv4(value) || isIpv6(value) || looksLikeDomain(value)
    }
}
