package com.wangyicha.ipcheck

import com.wangyicha.ipcheck.domain.IpType
import com.wangyicha.ipcheck.domain.MergedIntel
import com.wangyicha.ipcheck.domain.NativeKind
import com.wangyicha.ipcheck.domain.PurityGrade
import com.wangyicha.ipcheck.domain.PurityScorer
import com.wangyicha.ipcheck.domain.RiskFlags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PurityScorerTest {

    @Test
    fun residentialNativeCleanIpGetsHighGrade() {
        val intel = MergedIntel(
            ip = "61.135.169.125",
            countryCode = "CN",
            isp = "中国电信",
            organization = "ChinaNet",
            asn = 4134,
            ipType = IpType.RESIDENTIAL,
            nativeKind = NativeKind.NATIVE,
            risk = RiskFlags(),
        )
        val score = PurityScorer.score(intel)
        assertTrue(score.score >= 90)
        assertEquals(PurityGrade.S, score.grade)
        assertTrue(score.factors.any { it.label == "住宅家宽" && it.delta > 0 })
        assertTrue(score.factors.any { it.label == "原生 IP" })
    }

    @Test
    fun datacenterProxyVpnTorDropsToLowGrade() {
        val intel = MergedIntel(
            ip = "1.2.3.4",
            ipType = IpType.DATACENTER,
            nativeKind = NativeKind.BROADCAST,
            risk = RiskFlags(proxy = true, vpn = true, tor = true, hosting = true, abuse = true, crawler = true),
            riskScoreHint = 90,
        )
        val score = PurityScorer.score(intel)
        assertTrue(score.score <= 20)
        assertEquals(PurityGrade.D, score.grade)
        assertTrue(score.factors.any { it.label.contains("Tor") && it.delta < 0 })
        assertTrue(score.factors.any { it.label.contains("广播") })
    }

    @Test
    fun gradeBoundaries() {
        assertEquals(PurityGrade.S, PurityScorer.gradeOf(90))
        assertEquals(PurityGrade.A, PurityScorer.gradeOf(89))
        assertEquals(PurityGrade.A, PurityScorer.gradeOf(80))
        assertEquals(PurityGrade.B, PurityScorer.gradeOf(79))
        assertEquals(PurityGrade.B, PurityScorer.gradeOf(65))
        assertEquals(PurityGrade.C, PurityScorer.gradeOf(64))
        assertEquals(PurityGrade.C, PurityScorer.gradeOf(45))
        assertEquals(PurityGrade.D, PurityScorer.gradeOf(44))
        assertEquals(PurityGrade.D, PurityScorer.gradeOf(0))
    }

    @Test
    fun mobileIsBetterThanDatacenterButBelowResidential() {
        val mobile = PurityScorer.score(
            MergedIntel(ip = "1.1.1.1", ipType = IpType.MOBILE, nativeKind = NativeKind.NATIVE, risk = RiskFlags(mobile = true)),
        )
        val dc = PurityScorer.score(
            MergedIntel(ip = "1.1.1.1", ipType = IpType.DATACENTER, nativeKind = NativeKind.UNKNOWN, risk = RiskFlags(hosting = true)),
        )
        val home = PurityScorer.score(
            MergedIntel(ip = "1.1.1.1", ipType = IpType.RESIDENTIAL, nativeKind = NativeKind.NATIVE, risk = RiskFlags()),
        )
        assertTrue(home.score > mobile.score)
        assertTrue(mobile.score > dc.score)
    }
}
