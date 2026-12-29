package com.wangyicha.ipcheck.data

import com.wangyicha.ipcheck.domain.IpAddressUtils
import com.wangyicha.ipcheck.domain.IpParsers
import com.wangyicha.ipcheck.domain.ProbeEndpointResult
import com.wangyicha.ipcheck.domain.ProbeScope
import com.wangyicha.ipcheck.domain.SourceIntel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.URLEncoder

class IpProbeRepository(
    private val http: HttpEngine = HttpEngine(),
) {
    suspend fun probeCurrentExit(): ProbeBundle = supervisorScope {
        val domestic = listOf(
            async(Dispatchers.IO) { probeIpIpNet() },
            async(Dispatchers.IO) { probe3322() },
            async(Dispatchers.IO) { probeCipCc(null) },
            async(Dispatchers.IO) { probeOray() },
        )
        val international = listOf(
            async(Dispatchers.IO) { probeIpify(v6 = false) },
            async(Dispatchers.IO) { probeIpify(v6 = true) },
            async(Dispatchers.IO) { probeCloudflare() },
            async(Dispatchers.IO) { probeIdentMe() },
            async(Dispatchers.IO) { probeIcanhaz() },
        )
        val domesticResults = domestic.awaitAll()
        val internationalResults = international.awaitAll()
        val exitIp = internationalResults.mapNotNull { it.ip }.firstOrNull { IpAddressUtils.isIpv4(it) }
            ?: domesticResults.mapNotNull { it.ip }.firstOrNull()
        val intel = if (exitIp != null) lookupIp(exitIp) else emptyList()
        val ipv6 = internationalResults.mapNotNull { it.ip }.firstOrNull { IpAddressUtils.isIpv6(it) }
            ?: probeIpv6Fallback()
        ProbeBundle(
            domestic = domesticResults,
            international = internationalResults,
            intelSources = intel,
            ipv6 = ipv6,
        )
    }

    suspend fun lookupTarget(raw: String): LookupBundle = withContext(Dispatchers.IO) {
        val input = raw.trim()
        val resolved = resolveTarget(input)
        val ip = resolved.ip ?: return@withContext LookupBundle(
            query = input,
            resolvedIp = null,
            sources = emptyList(),
            error = resolved.error ?: "无法解析目标",
        )
        LookupBundle(
            query = input,
            resolvedIp = ip,
            sources = lookupIp(ip),
            error = null,
        )
    }

    suspend fun lookupIp(ip: String): List<SourceIntel> = supervisorScope {
        val encoded = URLEncoder.encode(ip, "UTF-8")
        val jobs = listOf(
            async(Dispatchers.IO) { intelIpApi(ip) },
            async(Dispatchers.IO) { intelIpWho(ip) },
            async(Dispatchers.IO) { intelIpApiIs(ip) },
            async(Dispatchers.IO) { intelIpInfo(ip) },
            async(Dispatchers.IO) { intelGeoJs(ip) },
            async(Dispatchers.IO) { intelProxyCheck(ip) },
            async(Dispatchers.IO) { probeCipCc(ip) },
        )
        jobs.awaitAll().also { /* keep encoded referenced for clarity */ encoded }
    }

    suspend fun enrichHop(ip: String): SourceIntel = withContext(Dispatchers.IO) {
        val who = intelIpWho(ip)
        if (who.success && (!who.isp.isNullOrBlank() || who.asn != null)) return@withContext who
        val api = intelIpApi(ip)
        if (api.success) return@withContext api
        intelIpInfo(ip)
    }

    private fun probeIpIpNet(): SourceIntel {
        val https = http.get("https://myip.ipip.net")
        val result = if (https.ok) https else http.get("http://myip.ipip.net")
        return if (result.body != null) IpParsers.parseIpIpNet(result.body, result.latencyMs)
        else SourceIntel("myip.ipip.net", ProbeScope.DOMESTIC, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probe3322(): SourceIntel {
        val result = http.get("http://ip.3322.net")
        return if (result.body != null) IpParsers.parsePlainIp("ip.3322.net", ProbeScope.DOMESTIC, result.body, result.latencyMs)
        else SourceIntel("ip.3322.net", ProbeScope.DOMESTIC, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeCipCc(ip: String?): SourceIntel {
        val url = if (ip.isNullOrBlank()) "http://cip.cc" else "http://cip.cc/$ip"
        val result = http.get(url)
        val scope = if (ip.isNullOrBlank()) ProbeScope.DOMESTIC else ProbeScope.LOOKUP
        return if (result.body != null) IpParsers.parseCipCc(result.body, result.latencyMs, scope)
        else SourceIntel("cip.cc", scope, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeOray(): SourceIntel {
        val result = http.get("http://ddns.oray.com/checkip")
        return if (result.body != null) IpParsers.parseOray(result.body, result.latencyMs)
        else SourceIntel("ddns.oray.com", ProbeScope.DOMESTIC, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeIpify(v6: Boolean): SourceIntel {
        val url = if (v6) "https://api64.ipify.org?format=json" else "https://api.ipify.org?format=json"
        val source = if (v6) "api64.ipify.org" else "api.ipify.org"
        val result = http.get(url)
        return if (result.body != null) IpParsers.parseIpify(result.body, result.latencyMs, source, ProbeScope.INTERNATIONAL)
        else SourceIntel(source, ProbeScope.INTERNATIONAL, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeCloudflare(): SourceIntel {
        val result = http.get("https://www.cloudflare.com/cdn-cgi/trace")
        return if (result.body != null) IpParsers.parseCloudflareTrace(result.body, result.latencyMs)
        else SourceIntel("cloudflare-trace", ProbeScope.INTERNATIONAL, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeIdentMe(): SourceIntel {
        val result = http.get("https://ident.me")
        return if (result.body != null) IpParsers.parsePlainIp("ident.me", ProbeScope.INTERNATIONAL, result.body, result.latencyMs)
        else SourceIntel("ident.me", ProbeScope.INTERNATIONAL, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeIcanhaz(): SourceIntel {
        val result = http.get("https://ipv4.icanhazip.com")
        return if (result.body != null) IpParsers.parsePlainIp("icanhazip.com", ProbeScope.INTERNATIONAL, result.body, result.latencyMs)
        else SourceIntel("icanhazip.com", ProbeScope.INTERNATIONAL, latencyMs = result.latencyMs, error = result.error)
    }

    private fun probeIpv6Fallback(): String? {
        val result = http.get("https://api64.ipify.org")
        val ip = result.body?.let { IpAddressUtils.extractIp(it) }
        return ip?.takeIf { IpAddressUtils.isIpv6(it) }
    }

    private fun intelIpApi(ip: String): SourceIntel {
        val url =
            "http://ip-api.com/json/$ip?fields=status,message,country,countryCode,regionName,city,timezone,isp,org,as,asname,reverse,mobile,proxy,hosting,query&lang=zh-CN"
        val result = http.get(url)
        return if (result.body != null) IpParsers.parseIpApiCom(result.body, result.latencyMs, ProbeScope.LOOKUP)
        else SourceIntel("ip-api.com", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    private fun intelIpWho(ip: String): SourceIntel {
        val result = http.get("https://ipwho.is/$ip")
        return if (result.body != null) IpParsers.parseIpWhoIs(result.body, result.latencyMs, ProbeScope.LOOKUP)
        else SourceIntel("ipwho.is", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    private fun intelIpApiIs(ip: String): SourceIntel {
        val result = http.get("https://api.ipapi.is/?q=$ip")
        return if (result.body != null) IpParsers.parseIpApiIs(result.body, result.latencyMs, ProbeScope.LOOKUP)
        else SourceIntel("ipapi.is", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    private fun intelIpInfo(ip: String): SourceIntel {
        val result = http.get("https://ipinfo.io/$ip/json")
        return if (result.body != null) IpParsers.parseIpInfo(result.body, result.latencyMs, ProbeScope.LOOKUP)
        else SourceIntel("ipinfo.io", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    private fun intelGeoJs(ip: String): SourceIntel {
        val result = http.get("https://get.geojs.io/v1/ip/geo/$ip.json")
        return if (result.body != null) IpParsers.parseGeoJs(result.body, result.latencyMs, ProbeScope.LOOKUP)
        else SourceIntel("geojs.io", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    private fun intelProxyCheck(ip: String): SourceIntel {
        val result = http.get("https://proxycheck.io/v2/$ip?vpn=1&asn=1&risk=1")
        return if (result.body != null) IpParsers.parseProxyCheck(result.body, ip, result.latencyMs)
        else SourceIntel("proxycheck.io", ProbeScope.LOOKUP, ip = ip, latencyMs = result.latencyMs, error = result.error)
    }

    fun resolveTarget(input: String): ResolveResult {
        val value = input.trim()
        if (IpAddressUtils.isIpv4(value) || IpAddressUtils.isIpv6(value)) {
            return ResolveResult(value, null)
        }
        if (!IpAddressUtils.looksLikeDomain(value) && !value.contains(".")) {
            return ResolveResult(null, "请输入合法的 IPv4 / IPv6 或域名")
        }
        return try {
            val all = InetAddress.getAllByName(value)
            val ipv4 = all.firstOrNull { it.hostAddress?.contains(":") == false }?.hostAddress
            val any = ipv4 ?: all.firstOrNull()?.hostAddress
            if (any.isNullOrBlank()) ResolveResult(null, "域名没有可用解析结果")
            else ResolveResult(any, null)
        } catch (e: Exception) {
            ResolveResult(null, e.message ?: "域名解析失败")
        }
    }

    fun toEndpoint(intel: SourceIntel): ProbeEndpointResult = ProbeEndpointResult(
        name = intel.source,
        scope = intel.scope,
        ip = intel.ip,
        latencyMs = intel.latencyMs,
        country = intel.country,
        isp = intel.isp,
        organization = intel.organization,
        error = intel.error,
    )
}

data class ProbeBundle(
    val domestic: List<SourceIntel>,
    val international: List<SourceIntel>,
    val intelSources: List<SourceIntel>,
    val ipv6: String?,
)

data class LookupBundle(
    val query: String,
    val resolvedIp: String?,
    val sources: List<SourceIntel>,
    val error: String?,
)

data class ResolveResult(val ip: String?, val error: String?)
