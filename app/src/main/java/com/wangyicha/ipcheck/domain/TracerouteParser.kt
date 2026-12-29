package com.wangyicha.ipcheck.domain

object TracerouteParser {

    data class ParsedPing(
        val ip: String?,
        val latencyMs: Double?,
        val timeout: Boolean,
        val reached: Boolean,
        val ttlExceeded: Boolean,
    )

    fun parsePingOutput(output: String, destination: String?): ParsedPing {
        val text = output.trim()
        if (text.isEmpty()) {
            return ParsedPing(null, null, timeout = true, reached = false, ttlExceeded = false)
        }
        val lower = text.lowercase()
        val timeout = lower.contains("timeout") ||
            lower.contains("100% packet loss") ||
            lower.contains("0 received") ||
            lower.contains("unknown host") ||
            lower.contains("network is unreachable")
        val ttlExceeded = lower.contains("time to live exceeded") ||
            lower.contains("ttl exceeded") ||
            lower.contains("time exceeded")
        val fromIp = Regex("""(?i)from\s+([0-9a-fA-F:.]+)""").find(text)?.groupValues?.getOrNull(1)
            ?.trimEnd(':')
        val bytesFrom = Regex("""(?i)bytes from\s+([0-9a-fA-F:.]+)""").find(text)?.groupValues?.getOrNull(1)
            ?.trimEnd(':')
        val time = Regex("""time[=<]\s*([0-9.]+)\s*ms""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val ip = IpAddressUtils.normalizeIp(bytesFrom ?: fromIp)
        val reached = ip != null && destination != null && ip == destination && !ttlExceeded
        val isTimeout = ip == null && (timeout || text.isBlank())
        return ParsedPing(
            ip = ip,
            latencyMs = time,
            timeout = isTimeout,
            reached = reached || (ip != null && destination != null && ip == destination),
            ttlExceeded = ttlExceeded,
        )
    }

    fun hopFromPing(ttl: Int, output: String, destination: String?): TracerouteHop {
        val parsed = parsePingOutput(output, destination)
        val ip = parsed.ip
        return TracerouteHop(
            ttl = ttl,
            ip = ip,
            latencyMs = parsed.latencyMs,
            timeout = parsed.timeout,
            reached = parsed.reached,
            privateHop = ip?.let { IpAddressUtils.isPrivateOrLocal(it) } == true,
        )
    }

    fun icmpLikelyBlocked(hops: List<TracerouteHop>): Boolean {
        if (hops.isEmpty()) return true
        val responded = hops.count { !it.ip.isNullOrBlank() }
        return responded == 0
    }
}
