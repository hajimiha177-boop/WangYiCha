package com.wangyicha.ipcheck.domain

object EnvironmentChecker {

    fun evaluate(intel: MergedIntel?, device: DeviceNetworkSnapshot): EnvironmentReport {
        val findings = mutableListOf<EnvironmentFinding>()
        val ipCountry = intel?.countryCode ?: CountryNames.codeOf(intel?.country)
        val tzCountry = CountryNames.timezoneCountryGuess(device.systemTimezone)
        val ipTzCountry = CountryNames.timezoneCountryGuess(intel?.timezone)

        if (ipCountry != null && tzCountry != null) {
            val ok = ipCountry == tzCountry || relatedChina(ipCountry, tzCountry)
            findings += EnvironmentFinding(
                title = "系统时区 vs 出口国家",
                consistent = ok,
                detail = if (ok) {
                    "系统时区 ${device.systemTimezone} 与出口国家 ${intel?.countryZh ?: ipCountry} 相符"
                } else {
                    "系统时区 ${device.systemTimezone} 更接近 $tzCountry，出口国家为 ${intel?.countryZh ?: ipCountry}"
                },
            )
        } else {
            findings += EnvironmentFinding(
                title = "系统时区 vs 出口国家",
                consistent = true,
                detail = "时区 ${device.systemTimezone}，出口国家 ${intel?.countryZh ?: "未知"}（样本不足，不作冲突判定）",
            )
        }

        if (intel?.timezone != null && device.systemTimezone.isNotBlank()) {
            val ok = intel.timezone == device.systemTimezone || ipTzCountry == tzCountry
            findings += EnvironmentFinding(
                title = "IP 时区 vs 系统时区",
                consistent = ok || ipTzCountry == null,
                detail = "IP 时区 ${intel.timezone}，系统时区 ${device.systemTimezone}",
            )
        }

        val localeCountry = device.systemLocale.substringAfterLast('-', missingDelimiterValue = "")
            .substringAfterLast('_', missingDelimiterValue = "")
            .uppercase()
            .takeIf { it.length == 2 }
        if (ipCountry != null && localeCountry != null) {
            val ok = ipCountry == localeCountry || relatedChina(ipCountry, localeCountry) ||
                (localeCountry == "CN" && ipCountry in setOf("HK", "MO", "TW"))
            findings += EnvironmentFinding(
                title = "系统语言地区 vs 出口国家",
                consistent = ok,
                detail = "系统区域 $localeCountry，出口国家 $ipCountry",
            )
        } else {
            findings += EnvironmentFinding(
                title = "系统语言地区 vs 出口国家",
                consistent = true,
                detail = "系统语言 ${device.systemLocale}，出口国家 ${ipCountry ?: "未知"}",
            )
        }

        val simCountry = device.simCountryGuess ?: CountryNames.countryFromMcc(device.simMcc)
        if (simCountry != null && ipCountry != null) {
            val ok = simCountry == ipCountry || relatedChina(simCountry, ipCountry)
            findings += EnvironmentFinding(
                title = "SIM MCC vs 出口国家",
                consistent = ok,
                detail = "SIM MCC ${device.simMcc ?: "未知"}（$simCountry），出口国家 $ipCountry",
            )
        } else {
            findings += EnvironmentFinding(
                title = "SIM MCC vs 出口国家",
                consistent = true,
                detail = "SIM MCC ${device.simMcc ?: "未读取到"}，出口国家 ${ipCountry ?: "未知"}",
            )
        }

        findings += EnvironmentFinding(
            title = "VPN 状态",
            consistent = !device.vpnActive,
            detail = if (device.vpnActive) {
                "系统 VPN 隧道已开启${device.vpnInterface?.let { "（$it）" } ?: ""}，出口可能已被接管"
            } else {
                "未检测到系统 VPN 隧道"
            },
        )

        val dnsText = if (device.dnsServers.isEmpty()) "未读取到系统 DNS" else device.dnsServers.joinToString()
        val dnsLooksPublic = device.dnsServers.any {
            it.startsWith("8.8.") || it.startsWith("1.1.1.") || it.startsWith("9.9.9.") || it.startsWith("208.67.")
        }
        findings += EnvironmentFinding(
            title = "系统 DNS",
            consistent = device.dnsServers.isNotEmpty(),
            detail = if (dnsLooksPublic) "$dnsText（含公共 DNS，可能被 VPN/代理改写）" else dnsText,
        )

        if (!device.httpProxyHost.isNullOrBlank()) {
            findings += EnvironmentFinding(
                title = "系统 HTTP 代理",
                consistent = false,
                detail = "检测到系统代理 ${device.httpProxyHost}",
            )
        } else {
            findings += EnvironmentFinding(
                title = "系统 HTTP 代理",
                consistent = true,
                detail = "未设置系统 HTTP 代理",
            )
        }

        val overall = findings.filter { it.title != "系统 DNS" }.all { it.consistent }
        return EnvironmentReport(findings, overall)
    }

    private fun relatedChina(a: String, b: String): Boolean {
        val china = setOf("CN", "HK", "MO", "TW")
        return a in china && b in china
    }
}
