package com.wangyicha.ipcheck.traceroute

import com.wangyicha.ipcheck.data.HttpEngine
import com.wangyicha.ipcheck.data.IpProbeRepository
import com.wangyicha.ipcheck.domain.BackboneTagger
import com.wangyicha.ipcheck.domain.CountryNames
import com.wangyicha.ipcheck.domain.IpAddressUtils
import com.wangyicha.ipcheck.domain.LatencySample
import com.wangyicha.ipcheck.domain.TracerouteHop
import com.wangyicha.ipcheck.domain.TracerouteParser
import com.wangyicha.ipcheck.domain.TracerouteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress

class TracerouteEngine(
    private val repository: IpProbeRepository,
    private val http: HttpEngine = HttpEngine(),
) {
    suspend fun trace(target: String, maxHops: Int = 20): TracerouteResult = withContext(Dispatchers.IO) {
        val resolved = resolve(target)
        if (resolved == null) {
            return@withContext TracerouteResult(
                target = target,
                resolvedIp = null,
                hops = emptyList(),
                icmpAvailable = false,
                fallbackUsed = true,
                fallbackNote = "无法解析目标 $target，已改为多地区 HTTPS 延迟探测。",
                latencySamples = fallbackLatency(target),
                error = "解析失败",
            )
        }
        val hops = mutableListOf<TracerouteHop>()
        var reached = false
        var consecutiveTimeouts = 0
        for (ttl in 1..maxHops) {
            val output = pingWithTtl(resolved, ttl)
            val hop = TracerouteParser.hopFromPing(ttl, output, resolved)
            hops += hop
            if (hop.ip.isNullOrBlank()) consecutiveTimeouts++ else consecutiveTimeouts = 0
            if (hop.reached) {
                reached = true
                break
            }
            if (ttl >= 3 && TracerouteParser.icmpLikelyBlocked(hops)) {
                break
            }
            if (consecutiveTimeouts >= 6 && hops.none { !it.ip.isNullOrBlank() }) {
                break
            }
        }

        val icmpBlocked = TracerouteParser.icmpLikelyBlocked(hops)
        val enriched = if (!icmpBlocked) enrichHops(hops) else hops
        if (icmpBlocked || (!reached && enriched.none { !it.ip.isNullOrBlank() })) {
            TracerouteResult(
                target = target,
                resolvedIp = resolved,
                hops = enriched,
                icmpAvailable = false,
                fallbackUsed = true,
                fallbackNote = "当前设备或 VPN 隧道限制了 ICMP TTL 探测，已平滑降级为多地区 TCP/HTTPS 延迟与多端出口对比。这在非 root 安卓或部分 VPN 环境下属于正常现象。",
                latencySamples = fallbackLatency(target),
            )
        } else {
            TracerouteResult(
                target = target,
                resolvedIp = resolved,
                hops = enriched,
                icmpAvailable = true,
                fallbackUsed = false,
                fallbackNote = if (!reached) "已完成 $maxHops 跳探测，尚未明确到达目标，可能中途被过滤。" else null,
            )
        }
    }

    private suspend fun enrichHops(hops: List<TracerouteHop>): List<TracerouteHop> = coroutineScope {
        hops.map { hop ->
            async(Dispatchers.IO) {
                val ip = hop.ip ?: return@async hop
                if (hop.privateHop) {
                    return@async hop.copy(
                        country = "局域网",
                        isp = "本地/内网节点",
                        organization = "RFC1918 / 本地链路",
                    )
                }
                val intel = repository.enrichHop(ip)
                val tags = BackboneTagger.tagsFor(intel.asn, intel.asnOrg ?: intel.organization, intel.isp)
                hop.copy(
                    country = CountryNames.chineseName(intel.countryCode ?: intel.country) ?: intel.country,
                    countryCode = intel.countryCode,
                    isp = intel.isp,
                    organization = intel.organization ?: intel.asnOrg,
                    asn = intel.asn,
                    backboneTags = tags,
                )
            }
        }.awaitAll()
    }

    private fun pingWithTtl(host: String, ttl: Int): String {
        val commands = listOf(
            listOf("/system/bin/ping", "-c", "1", "-W", "1", "-t", ttl.toString(), host),
            listOf("ping", "-c", "1", "-W", "1", "-t", ttl.toString(), host),
            listOf("/system/bin/ping", "-c", "1", "-w", "1", "-t", ttl.toString(), host),
        )
        var last = ""
        for (cmd in commands) {
            last = runCommand(cmd)
            if (last.isNotBlank() && !last.contains("invalid option") && !last.contains("unknown option") && !last.contains("Unknown option")) {
                return last
            }
        }
        return last
    }

    private fun runCommand(cmd: List<String>): String {
        return try {
            val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            process.waitFor()
            output
        } catch (e: Exception) {
            e.message ?: ""
        }
    }

    private fun resolve(target: String): String? {
        val value = target.trim()
        if (IpAddressUtils.isIpv4(value) || IpAddressUtils.isIpv6(value)) return value
        return try {
            InetAddress.getByName(value).hostAddress
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fallbackLatency(target: String): List<LatencySample> = coroutineScope {
        val probes = listOf(
            "百度" to "https://www.baidu.com",
            "阿里云" to "https://www.aliyun.com",
            "Cloudflare" to "https://www.cloudflare.com/cdn-cgi/trace",
            "Google" to "https://www.google.com/generate_204",
            "目标站点" to guessTargetUrl(target),
        )
        probes.map { (name, url) ->
            async(Dispatchers.IO) {
                val result = http.measureLatency(url)
                LatencySample(
                    name = name,
                    url = url,
                    latencyMs = result.latencyMs,
                    ok = result.error == null,
                    error = result.error,
                )
            }
        }.awaitAll()
    }

    private fun guessTargetUrl(target: String): String {
        val value = target.trim()
        return if (IpAddressUtils.isIpv4(value) || IpAddressUtils.isIpv6(value)) {
            "https://www.cloudflare.com/cdn-cgi/trace"
        } else {
            "https://$value"
        }
    }
}
