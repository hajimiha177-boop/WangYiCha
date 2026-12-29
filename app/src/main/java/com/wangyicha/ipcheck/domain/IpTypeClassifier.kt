package com.wangyicha.ipcheck.domain

object IpTypeClassifier {
    private val datacenterHints = listOf(
        "amazon", "aws", "google cloud", "google llc", "microsoft", "azure", "digitalocean",
        "linode", "akamai", "vultr", "choopa", "hetzner", "ovh", "contabo", "leaseweb",
        "alibaba", "aliyun", "tencent", "huawei cloud", "ucloud", "oracle cloud", "cloudflare",
        "datacamp", "cdn77", "m247", "psychz", "colocrossing", "hostinger", "linode",
        "bandwagon", "racknerd", "dmzhost", "xtom", "gcore", "zenlayer", "kaopu",
        "idc", "数据中心", "机房", "阿里云", "腾讯云", "华为云", "ucloud",
    )
    private val mobileHints = listOf(
        "mobile", "wireless", "cellular", "lte", "5g", "cmcc", "chinamobile",
        "移动", "cmnet", "unicom mobile", "china mobile",
    )
    private val residentialHints = listOf(
        "chinanet", "china telecom", "china unicom", "telecom", "unicom", "comcast",
        "verizon", "at&t", "spectrum", "charter", "cox", "residential", "broadband",
        "电信", "联通", "宽带", "家宽", "鹏博士", "长城宽带", "广电",
    )
    private val businessHints = listOf(
        "enterprise", "business", "company", "corp", "专线", "政企", "教育网", "cernet",
    )

    fun classify(intel: MergedIntel): IpType {
        if (intel.risk.mobile || intel.ipType == IpType.MOBILE) return IpType.MOBILE
        if (intel.risk.hosting || intel.ipType == IpType.DATACENTER) return IpType.DATACENTER
        if (intel.ipType != IpType.UNKNOWN) return intel.ipType
        val blob = listOfNotNull(intel.isp, intel.organization, intel.asnOrg, intel.hostname)
            .joinToString(" ")
            .lowercase()
        if (mobileHints.any { blob.contains(it) } && !blob.contains("chinanet")) return IpType.MOBILE
        if (datacenterHints.any { blob.contains(it) }) return IpType.DATACENTER
        if (businessHints.any { blob.contains(it) }) return IpType.BUSINESS
        if (residentialHints.any { blob.contains(it) }) return IpType.RESIDENTIAL
        return IpType.UNKNOWN
    }

    fun nativeKind(locationCountry: String?, asnCountry: String?, hostname: String?): NativeKind {
        val loc = CountryNames.codeOf(locationCountry) ?: locationCountry?.uppercase()
        val asn = CountryNames.codeOf(asnCountry) ?: asnCountry?.uppercase()
        if (!loc.isNullOrBlank() && !asn.isNullOrBlank()) {
            return if (loc == asn) NativeKind.NATIVE else NativeKind.BROADCAST
        }
        val host = hostname?.lowercase().orEmpty()
        if (host.contains("amazonaws.com") || host.contains("googleusercontent.com") || host.contains("cloudfront")) {
            return NativeKind.UNKNOWN
        }
        return NativeKind.UNKNOWN
    }
}
