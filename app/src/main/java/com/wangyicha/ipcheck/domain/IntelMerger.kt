package com.wangyicha.ipcheck.domain

object IntelMerger {

    fun majorityIp(sources: List<SourceIntel>, family: IpFamily? = null): String? {
        val ips = sources.mapNotNull { it.ip?.trim() }
            .filter { family == null || IpAddressUtils.familyOf(it) == family }
        if (ips.isEmpty()) return null
        return ips.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    fun merge(sources: List<SourceIntel>, preferredIp: String? = null): MergedIntel? {
        val ok = sources.filter { it.success }
        if (ok.isEmpty() && preferredIp.isNullOrBlank()) return null
        val ip = preferredIp?.takeIf { it.isNotBlank() }
            ?: majorityIp(ok, IpFamily.IPV4)
            ?: majorityIp(ok)
            ?: return null
        val related = ok.filter { it.ip == ip }.ifEmpty { ok }
        val ipv4 = if (IpAddressUtils.isIpv4(ip)) ip else majorityIp(ok, IpFamily.IPV4)
        val ipv6 = if (IpAddressUtils.isIpv6(ip)) ip else majorityIp(ok, IpFamily.IPV6)

        val countryCode = firstNonBlank(related.map { it.countryCode } + ok.map { it.countryCode })
            ?: CountryNames.codeOf(firstNonBlank(related.map { it.country } + ok.map { it.country }))
        val country = firstNonBlank(related.map { it.country } + ok.map { it.country }) ?: countryCode
        val region = firstNonBlank(related.map { it.region } + ok.map { it.region })
        val city = firstNonBlank(related.map { it.city } + ok.map { it.city })
        val timezone = firstNonBlank(related.map { it.timezone } + ok.map { it.timezone })
        val isp = preferIsp(related) ?: preferIsp(ok)
        val organization = firstNonBlank(
            related.map { it.organization } + related.map { it.asnOrg } + ok.map { it.organization } + ok.map { it.asnOrg },
        )
        val asn = related.mapNotNull { it.asn }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            ?: ok.mapNotNull { it.asn }.firstOrNull()
        val asnOrg = firstNonBlank(related.map { it.asnOrg } + ok.map { it.asnOrg } + listOf(organization))
        val hostname = firstNonBlank(related.map { it.hostname } + ok.map { it.hostname })
        val risk = (related + ok).fold(RiskFlags()) { acc, item -> acc.merge(item.risk) }
        val typeHint = (related + ok).mapNotNull { it.ipTypeHint }.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key ?: IpType.UNKNOWN
        val nativeCountry = firstNonBlank(related.map { it.nativeCountryCode } + ok.map { it.nativeCountryCode })
        val riskHint = (related + ok).mapNotNull { it.riskScoreHint }.maxOrNull()

        var merged = MergedIntel(
            ip = ip,
            ipv4 = ipv4,
            ipv6 = ipv6,
            country = country,
            countryCode = countryCode,
            countryZh = CountryNames.chineseName(countryCode ?: country),
            region = region,
            city = city,
            timezone = timezone,
            isp = isp,
            organization = organization,
            asn = asn,
            asnOrg = asnOrg,
            hostname = hostname,
            ipType = typeHint,
            nativeKind = NativeKind.UNKNOWN,
            risk = risk,
            riskScoreHint = riskHint,
            sourcesUsed = ok.map { it.source }.distinct(),
            sourceCount = ok.size,
        )
        val classified = IpTypeClassifier.classify(merged)
        val hosting = merged.risk.hosting || classified == IpType.DATACENTER
        val mobile = merged.risk.mobile || classified == IpType.MOBILE
        merged = merged.copy(
            ipType = classified,
            risk = merged.risk.copy(hosting = hosting, mobile = mobile),
            nativeKind = IpTypeClassifier.nativeKind(countryCode ?: country, nativeCountry, hostname),
        )
        if (merged.nativeKind == NativeKind.UNKNOWN && classified == IpType.RESIDENTIAL) {
            merged = merged.copy(nativeKind = NativeKind.NATIVE)
        }
        return merged
    }

    private fun preferIsp(sources: List<SourceIntel>): String? {
        val ranked = sources.sortedByDescending { ispWeight(it.source) }
        return firstNonBlank(ranked.map { it.isp })
    }

    private fun ispWeight(source: String): Int = when (source) {
        "ip-api.com" -> 6
        "ipwho.is" -> 5
        "cip.cc" -> 5
        "myip.ipip.net" -> 4
        "proxycheck.io" -> 4
        "ipinfo.io" -> 3
        "ipapi.is" -> 3
        "geojs.io" -> 2
        else -> 1
    }

    private fun firstNonBlank(values: List<String?>): String? =
        values.mapNotNull { it?.trim()?.takeIf { v -> v.isNotEmpty() && v != "null" } }.firstOrNull()
}
