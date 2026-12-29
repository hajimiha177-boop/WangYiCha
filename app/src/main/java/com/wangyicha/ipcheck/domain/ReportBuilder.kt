package com.wangyicha.ipcheck.domain

object ReportBuilder {
    fun build(report: FullReport): String {
        val intel = report.intel
        val purity = report.purity
        val sb = StringBuilder()
        sb.appendLine("【网易查检测报告】")
        sb.appendLine("生成时间：${report.generatedAt}")
        sb.appendLine()
        sb.appendLine("一、当前出口")
        sb.appendLine("IPv4：${report.ipv4 ?: intel?.ipv4 ?: "未获得"}")
        sb.appendLine("IPv6：${report.ipv6 ?: intel?.ipv6 ?: "未获得"}")
        if (intel != null) {
            sb.appendLine("国家/地区：${intel.countryZh ?: intel.country ?: "未知"} ${intel.region ?: ""} ${intel.city ?: ""}".trim())
            sb.appendLine("时区：${intel.timezone ?: "未知"}")
            sb.appendLine("IP 运营商（ISP）：${intel.isp ?: "未知"}")
            sb.appendLine("所属组织 / ASN：${AsnParser.formatAsn(intel.asn, intel.asnOrg ?: intel.organization)}")
            sb.appendLine("IP 类型：${intel.ipType.labelZh}")
            sb.appendLine("原生属性：${intel.nativeKind.labelZh}")
            val risks = intel.risk.activeLabels()
            sb.appendLine("风险标记：${if (risks.isEmpty()) "未见明显风险标记" else risks.joinToString("、")}")
        }
        sb.appendLine()
        sb.appendLine("二、IP 纯净度")
        if (purity != null) {
            sb.appendLine("评分：${purity.score} / 100    等级：${purity.grade.label}")
            purity.factors.forEach { factor ->
                val sign = if (factor.delta > 0) "+" else ""
                sb.appendLine("· ${factor.label}（$sign${factor.delta}）：${factor.detail}")
            }
        } else {
            sb.appendLine("暂无评分")
        }
        sb.appendLine()
        sb.appendLine("三、IP 中转")
        val relay = report.relay
        if (relay != null) {
            sb.appendLine("判定：${relay.kind.labelZh}")
            sb.appendLine(relay.summary)
            relay.reasons.forEach { sb.appendLine("· $it") }
            sb.appendLine("国内视角 IP：${relay.domesticIp ?: "未获得"}（${relay.domesticCountry ?: "未知"}）")
            sb.appendLine("国际落地 IP：${relay.internationalIp ?: "未获得"}（${relay.internationalCountry ?: "未知"}）")
            sb.appendLine("系统 VPN：${if (relay.vpnActive) "已开启" else "未开启"}")
        } else {
            sb.appendLine("尚未完成中转对比")
        }
        if (report.probes.isNotEmpty()) {
            sb.appendLine("多端探测：")
            report.probes.forEach { probe ->
                val status = probe.ip ?: (probe.error ?: "失败")
                val latency = probe.latencyMs?.let { "${it}ms" } ?: "-"
                sb.appendLine("· ${probe.name} [$latency] $status")
            }
        }
        sb.appendLine()
        sb.appendLine("四、环境一致性")
        val env = report.environment
        if (env != null) {
            sb.appendLine(if (env.overallConsistent) "总体：基本一致" else "总体：存在不一致项")
            env.findings.forEach { finding ->
                sb.appendLine("· ${finding.title}：${if (finding.consistent) "一致" else "需关注"} — ${finding.detail}")
            }
        } else {
            sb.appendLine("暂无环境数据")
        }
        report.device?.let { device ->
            sb.appendLine("网络类型：${device.networkType}")
            sb.appendLine("系统时区：${device.systemTimezone}")
            sb.appendLine("系统语言：${device.systemLocale}")
        }
        report.traceroute?.let { trace ->
            sb.appendLine()
            sb.appendLine("五、路由追踪 ${trace.target} → ${trace.resolvedIp ?: "-"}")
            if (trace.fallbackUsed) {
                sb.appendLine(trace.fallbackNote ?: "ICMP 探测受限，已降级为延迟与出口对比。")
            }
            trace.hops.forEach { hop ->
                val ip = hop.ip ?: "*"
                val tags = if (hop.backboneTags.isEmpty()) "" else "  [${hop.backboneTags.joinToString()}]"
                sb.appendLine("${hop.ttl}. $ip  ${hop.latencyMs?.let { "${it}ms" } ?: "*"}  ${hop.country ?: ""} ${hop.isp ?: ""}$tags")
            }
        }
        sb.appendLine()
        sb.appendLine("数据来自免 Key 公共接口，结果仅供网络环境自检参考。")
        return sb.toString().trim()
    }
}
