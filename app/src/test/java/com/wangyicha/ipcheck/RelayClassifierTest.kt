package com.wangyicha.ipcheck

import com.wangyicha.ipcheck.domain.RelayClassifier
import com.wangyicha.ipcheck.domain.RelayKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayClassifierTest {

    @Test
    fun sameDomesticAndInternationalIpIsDirect() {
        val result = RelayClassifier.classify(
            domesticIps = listOf("61.135.169.121"),
            internationalIps = listOf("61.135.169.121"),
            domesticCountry = "中国",
            internationalCountry = "CN",
            vpnActive = false,
            proxyLikely = false,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.DIRECT, result.kind)
        assertTrue(result.summary.contains("直连"))
    }

    @Test
    fun vpnOrProxyFlagsRelay() {
        val vpn = RelayClassifier.classify(
            domesticIps = listOf("61.135.169.121"),
            internationalIps = listOf("8.8.8.8"),
            domesticCountry = "中国",
            internationalCountry = "美国",
            vpnActive = true,
            proxyLikely = false,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.PROXY_VPN, vpn.kind)

        val proxy = RelayClassifier.classify(
            domesticIps = listOf("1.1.1.1"),
            internationalIps = listOf("1.1.1.1"),
            domesticCountry = "US",
            internationalCountry = "US",
            vpnActive = false,
            proxyLikely = true,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.PROXY_VPN, proxy.kind)
    }

    @Test
    fun chinaDomesticOverseasLandingIsSplit() {
        val result = RelayClassifier.classify(
            domesticIps = listOf("114.114.114.114"),
            internationalIps = listOf("8.8.8.8"),
            domesticCountry = "中国",
            internationalCountry = "美国",
            vpnActive = false,
            proxyLikely = false,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.SPLIT, result.kind)
        assertTrue(result.reasons.any { it.contains("分流") || it.contains("中国") })
    }

    @Test
    fun multipleInternationalExitsAreMultiExit() {
        val result = RelayClassifier.classify(
            domesticIps = listOf("203.0.113.10"),
            internationalIps = listOf("198.51.100.8", "198.51.100.20"),
            domesticCountry = "US",
            internationalCountry = "US",
            vpnActive = false,
            proxyLikely = false,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.MULTI_EXIT, result.kind)
        assertEquals(2, result.uniqueInternationalIps.size)
    }

    @Test
    fun missingDomesticFallsBackToUnknown() {
        val result = RelayClassifier.classify(
            domesticIps = emptyList(),
            internationalIps = listOf("9.9.9.9"),
            domesticCountry = null,
            internationalCountry = "US",
            vpnActive = false,
            proxyLikely = false,
            systemHttpProxy = false,
        )
        assertEquals(RelayKind.UNKNOWN, result.kind)
    }
}
