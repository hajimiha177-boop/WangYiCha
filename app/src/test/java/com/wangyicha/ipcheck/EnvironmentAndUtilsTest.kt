package com.wangyicha.ipcheck

import com.wangyicha.ipcheck.domain.CountryNames
import com.wangyicha.ipcheck.domain.DeviceNetworkSnapshot
import com.wangyicha.ipcheck.domain.EnvironmentChecker
import com.wangyicha.ipcheck.domain.IpAddressUtils
import com.wangyicha.ipcheck.domain.IpType
import com.wangyicha.ipcheck.domain.MergedIntel
import com.wangyicha.ipcheck.domain.NativeKind
import com.wangyicha.ipcheck.domain.ReportBuilder
import com.wangyicha.ipcheck.domain.FullReport
import com.wangyicha.ipcheck.domain.PurityScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvironmentAndUtilsTest {

    @Test
    fun ipAndDomainValidation() {
        assertTrue(IpAddressUtils.isIpv4("8.8.8.8"))
        assertFalse(IpAddressUtils.isIpv4("8.8.8.999"))
        assertTrue(IpAddressUtils.isPrivateOrLocal("192.168.0.1"))
        assertTrue(IpAddressUtils.isPrivateOrLocal("10.1.2.3"))
        assertTrue(IpAddressUtils.looksLikeDomain("dns.google"))
        assertTrue(IpAddressUtils.isQueryableTarget("1.1.1.1"))
        assertEquals("🇺🇸", CountryNames.flagEmoji("US"))
        assertEquals("中国", CountryNames.chineseName("CN"))
        assertEquals("CN", CountryNames.countryFromMcc("46001"))
    }

    @Test
    fun environmentDetectsTimezoneMismatchAndVpn() {
        val intel = MergedIntel(
            ip = "8.8.8.8",
            country = "United States",
            countryCode = "US",
            countryZh = "美国",
            timezone = "America/Los_Angeles",
            isp = "Google LLC",
            ipType = IpType.DATACENTER,
            nativeKind = NativeKind.UNKNOWN,
        )
        val device = DeviceNetworkSnapshot(
            networkType = "Wi-Fi",
            vpnActive = true,
            vpnInterface = "tun0",
            dnsServers = listOf("8.8.8.8"),
            systemTimezone = "Asia/Shanghai",
            systemLocale = "zh-CN",
            simMcc = "460",
            simCountryGuess = "CN",
            httpProxyHost = null,
        )
        val report = EnvironmentChecker.evaluate(intel, device)
        assertFalse(report.overallConsistent)
        assertTrue(report.findings.any { it.title.contains("时区") && !it.consistent })
        assertTrue(report.findings.any { it.title.contains("VPN") && !it.consistent })
        assertTrue(report.findings.any { it.title.contains("SIM") && !it.consistent })
    }

    @Test
    fun reportContainsChineseSections() {
        val intel = MergedIntel(
            ip = "8.8.8.8",
            ipv4 = "8.8.8.8",
            countryZh = "美国",
            isp = "Google LLC",
            asn = 15169,
            asnOrg = "Google LLC",
            ipType = IpType.DATACENTER,
        )
        val text = ReportBuilder.build(
            FullReport(
                generatedAt = "2026-12-29 12:00:00",
                intel = intel,
                purity = PurityScorer.score(intel),
                ipv4 = "8.8.8.8",
                ipv6 = null,
                relay = null,
                device = null,
                environment = null,
                probes = emptyList(),
                traceroute = null,
            ),
        )
        assertTrue(text.contains("网易查检测报告"))
        assertTrue(text.contains("IP 运营商"))
        assertTrue(text.contains("AS15169"))
        assertTrue(text.contains("纯净度"))
    }
}
