package com.wangyicha.ipcheck.domain

enum class IpFamily { IPV4, IPV6, UNKNOWN }

enum class IpType(val labelZh: String) {
    RESIDENTIAL("住宅家宽"),
    MOBILE("移动宽带"),
    BUSINESS("商业宽带"),
    DATACENTER("机房数据中心"),
    UNKNOWN("类型待确认"),
}

enum class NativeKind(val labelZh: String) {
    NATIVE("原生 IP"),
    BROADCAST("广播 IP"),
    UNKNOWN("原生属性待确认"),
}

enum class PurityGrade(val label: String) {
    S("S"),
    A("A"),
    B("B"),
    C("C"),
    D("D"),
}

enum class RelayKind(val labelZh: String) {
    DIRECT("直连无中转"),
    PROXY_VPN("代理或VPN中转"),
    SPLIT("国内外分流"),
    MULTI_EXIT("多出口中转"),
    UNKNOWN("中转状态待确认"),
}

enum class ProbeScope { DOMESTIC, INTERNATIONAL, LOOKUP }

data class RiskFlags(
    val proxy: Boolean = false,
    val vpn: Boolean = false,
    val tor: Boolean = false,
    val hosting: Boolean = false,
    val abuse: Boolean = false,
    val crawler: Boolean = false,
    val mobile: Boolean = false,
) {
    fun anyRisk(): Boolean = proxy || vpn || tor || hosting || abuse || crawler

    fun merge(other: RiskFlags): RiskFlags = RiskFlags(
        proxy = proxy || other.proxy,
        vpn = vpn || other.vpn,
        tor = tor || other.tor,
        hosting = hosting || other.hosting,
        abuse = abuse || other.abuse,
        crawler = crawler || other.crawler,
        mobile = mobile || other.mobile,
    )

    fun activeLabels(): List<String> = buildList {
        if (proxy) add("代理 Proxy")
        if (vpn) add("VPN")
        if (tor) add("Tor")
        if (hosting) add("机房 Hosting")
        if (abuse) add("滥用 Abuse")
        if (crawler) add("爬虫 Crawler")
    }
}

data class SourceIntel(
    val source: String,
    val scope: ProbeScope,
    val ip: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val region: String? = null,
    val city: String? = null,
    val timezone: String? = null,
    val isp: String? = null,
    val organization: String? = null,
    val asn: Int? = null,
    val asnOrg: String? = null,
    val hostname: String? = null,
    val ipTypeHint: IpType? = null,
    val nativeCountryCode: String? = null,
    val risk: RiskFlags = RiskFlags(),
    val riskScoreHint: Int? = null,
    val latencyMs: Long? = null,
    val rawSnippet: String? = null,
    val error: String? = null,
) {
    val success: Boolean get() = error == null && !ip.isNullOrBlank()
}

data class MergedIntel(
    val ip: String,
    val ipv4: String? = null,
    val ipv6: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val countryZh: String? = null,
    val region: String? = null,
    val city: String? = null,
    val timezone: String? = null,
    val isp: String? = null,
    val organization: String? = null,
    val asn: Int? = null,
    val asnOrg: String? = null,
    val hostname: String? = null,
    val ipType: IpType = IpType.UNKNOWN,
    val nativeKind: NativeKind = NativeKind.UNKNOWN,
    val risk: RiskFlags = RiskFlags(),
    val riskScoreHint: Int? = null,
    val sourcesUsed: List<String> = emptyList(),
    val sourceCount: Int = 0,
)

data class ScoreFactor(
    val label: String,
    val delta: Int,
    val detail: String,
)

data class PurityScore(
    val score: Int,
    val grade: PurityGrade,
    val factors: List<ScoreFactor>,
)

data class ProbeEndpointResult(
    val name: String,
    val scope: ProbeScope,
    val ip: String?,
    val latencyMs: Long?,
    val country: String? = null,
    val isp: String? = null,
    val organization: String? = null,
    val error: String? = null,
)

data class RelayAssessment(
    val kind: RelayKind,
    val summary: String,
    val reasons: List<String>,
    val domesticIp: String?,
    val internationalIp: String?,
    val domesticCountry: String?,
    val internationalCountry: String?,
    val vpnActive: Boolean,
    val uniqueDomesticIps: List<String>,
    val uniqueInternationalIps: List<String>,
)

data class DeviceNetworkSnapshot(
    val networkType: String,
    val vpnActive: Boolean,
    val vpnInterface: String?,
    val dnsServers: List<String>,
    val systemTimezone: String,
    val systemLocale: String,
    val simMcc: String?,
    val simCountryGuess: String?,
    val httpProxyHost: String?,
)

data class EnvironmentFinding(
    val title: String,
    val consistent: Boolean,
    val detail: String,
)

data class EnvironmentReport(
    val findings: List<EnvironmentFinding>,
    val overallConsistent: Boolean,
)

data class TracerouteHop(
    val ttl: Int,
    val ip: String?,
    val latencyMs: Double?,
    val timeout: Boolean,
    val reached: Boolean,
    val privateHop: Boolean = false,
    val country: String? = null,
    val countryCode: String? = null,
    val isp: String? = null,
    val organization: String? = null,
    val asn: Int? = null,
    val backboneTags: List<String> = emptyList(),
)

data class LatencySample(
    val name: String,
    val url: String,
    val latencyMs: Long?,
    val ok: Boolean,
    val error: String? = null,
)

data class TracerouteResult(
    val target: String,
    val resolvedIp: String?,
    val hops: List<TracerouteHop>,
    val icmpAvailable: Boolean,
    val fallbackUsed: Boolean,
    val fallbackNote: String?,
    val latencySamples: List<LatencySample> = emptyList(),
    val error: String? = null,
)

data class FullReport(
    val generatedAt: String,
    val intel: MergedIntel?,
    val purity: PurityScore?,
    val ipv4: String?,
    val ipv6: String?,
    val relay: RelayAssessment?,
    val device: DeviceNetworkSnapshot?,
    val environment: EnvironmentReport?,
    val probes: List<ProbeEndpointResult>,
    val traceroute: TracerouteResult?,
)
