package com.wangyicha.ipcheck.domain

object RelayClassifier {

    fun classify(
        domesticIps: List<String>,
        internationalIps: List<String>,
        domesticCountry: String?,
        internationalCountry: String?,
        vpnActive: Boolean,
        proxyLikely: Boolean,
        systemHttpProxy: Boolean,
    ): RelayAssessment {
        val domestic = domesticIps.mapNotNull { IpAddressUtils.normalizeIp(it) }.distinct()
        val international = internationalIps.mapNotNull { IpAddressUtils.normalizeIp(it) }.distinct()
        val domesticIp = domestic.firstOrNull()
        val internationalIp = international.firstOrNull()
        val reasons = mutableListOf<String>()

        val domesticCode = CountryNames.codeOf(domesticCountry) ?: domesticCountry
        val internationalCode = CountryNames.codeOf(internationalCountry) ?: internationalCountry
        val sameIp = domesticIp != null && internationalIp != null && domesticIp == internationalIp
        val samePrefix = IpAddressUtils.sameIpv4Prefix24(domesticIp, internationalIp)
        val countriesDiffer = !domesticCode.isNullOrBlank() &&
            !internationalCode.isNullOrBlank() &&
            domesticCode != internationalCode
        val chinaDomestic = domesticCode == "CN" || domesticCountry?.contains("中国") == true
        val overseasIntl = internationalCode != null && internationalCode != "CN"

        val uniqueIntl = international.size
        val uniqueDom = domestic.size
        val multiExit = uniqueIntl >= 2 || (uniqueDom >= 2 && uniqueIntl >= 1 && domesticIp != internationalIp)

        val kind = when {
            vpnActive || proxyLikely || systemHttpProxy -> {
                reasons += if (vpnActive) "系统检测到 VPN 隧道已开启" else "出口被标记为代理/VPN 或系统 HTTP 代理已启用"
                if (countriesDiffer) reasons += "国内视角与国际落地国家不一致：$domesticCountry → $internationalCountry"
                if (!sameIp && domesticIp != null && internationalIp != null) {
                    reasons += "国内视角 IP ($domesticIp) 与国际落地 IP ($internationalIp) 不同"
                }
                RelayKind.PROXY_VPN
            }
            multiExit && !sameIp -> {
                reasons += "多个探测入口返回了不同出口 IP：国内 ${domestic.joinToString()} / 国际 ${international.joinToString()}"
                RelayKind.MULTI_EXIT
            }
            chinaDomestic && overseasIntl && (countriesDiffer || !sameIp) -> {
                reasons += "国内直连视角位于中国大陆，国际落地为 $internationalCountry，符合分流/中转特征"
                if (domesticIp != null && internationalIp != null) {
                    reasons += "国内 IP $domesticIp，国际 IP $internationalIp"
                }
                RelayKind.SPLIT
            }
            sameIp || (samePrefix && !countriesDiffer) -> {
                reasons += "国内直连与国际探测看到的出口 IP 一致或处于同一网段"
                if (!domesticCountry.isNullOrBlank() || !internationalCountry.isNullOrBlank()) {
                    reasons += "落地国家/地区：${internationalCountry ?: domesticCountry}"
                }
                RelayKind.DIRECT
            }
            domesticIp != null && internationalIp != null && domesticIp != internationalIp && countriesDiffer -> {
                reasons += "不同探测源看到不同国家的出口，判定为分流或中转"
                RelayKind.SPLIT
            }
            domesticIp != null && internationalIp != null && domesticIp != internationalIp -> {
                reasons += "出口 IP 不完全一致，可能存在多出口或运营商 NAT"
                RelayKind.MULTI_EXIT
            }
            internationalIp != null && domesticIp == null -> {
                reasons += "国内直连探测未成功，仅获得国际出口，暂无法完整对比"
                RelayKind.UNKNOWN
            }
            else -> {
                reasons += "探测结果不足，无法判定中转状态"
                RelayKind.UNKNOWN
            }
        }

        val summary = when (kind) {
            RelayKind.DIRECT -> "当前更像直连出口，未见明显中转。"
            RelayKind.PROXY_VPN -> "检测到代理或 VPN 中转特征，国际流量可能经过隧道。"
            RelayKind.SPLIT -> "国内外出口不一致，流量可能被分流或经境外中转。"
            RelayKind.MULTI_EXIT -> "发现多个出口 IP，存在多出口或负载中转。"
            RelayKind.UNKNOWN -> "样本不足，请检查网络后重新检测。"
        }

        return RelayAssessment(
            kind = kind,
            summary = summary,
            reasons = reasons,
            domesticIp = domesticIp,
            internationalIp = internationalIp,
            domesticCountry = domesticCountry,
            internationalCountry = internationalCountry,
            vpnActive = vpnActive,
            uniqueDomesticIps = domestic,
            uniqueInternationalIps = international,
        )
    }
}
