package com.wangyicha.ipcheck

import com.wangyicha.ipcheck.domain.BackboneTagger
import com.wangyicha.ipcheck.domain.TracerouteParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TracerouteAndBackboneTest {

    @Test
    fun parseTtlExceededHop() {
        val output = """
            PING 8.8.8.8 (8.8.8.8) 56(84) bytes of data.
            From 192.168.1.1 icmp_seq=1 Time to live exceeded
        """.trimIndent()
        val hop = TracerouteParser.hopFromPing(1, output, "8.8.8.8")
        assertEquals("192.168.1.1", hop.ip)
        assertTrue(hop.privateHop)
        assertFalse(hop.reached)
        assertFalse(hop.timeout)
    }

    @Test
    fun parseToyboxReachedDestination() {
        val output = "64 bytes from 1.1.1.1: icmp_seq=0 ttl=54 time=12.345 ms"
        val parsed = TracerouteParser.parsePingOutput(output, "1.1.1.1")
        assertEquals("1.1.1.1", parsed.ip)
        assertEquals(12.345, parsed.latencyMs!!, 0.001)
        assertTrue(parsed.reached)
        val hop = TracerouteParser.hopFromPing(8, output, "1.1.1.1")
        assertTrue(hop.reached)
        assertFalse(hop.privateHop)
    }

    @Test
    fun parseTimeoutAndBlockedIcmp() {
        val timeout = TracerouteParser.hopFromPing(3, "Request timeout for icmp_seq 0", "8.8.8.8")
        assertTrue(timeout.timeout)
        assertEquals(null, timeout.ip)
        val hops = listOf(
            TracerouteParser.hopFromPing(1, "", "8.8.8.8"),
            TracerouteParser.hopFromPing(2, "100% packet loss", "8.8.8.8"),
            TracerouteParser.hopFromPing(3, "Request timeout for icmp_seq 1", "8.8.8.8"),
        )
        assertTrue(TracerouteParser.icmpLikelyBlocked(hops))
    }

    @Test
    fun parseFromWithoutColonToyboxVariant() {
        val output = "From 10.0.0.1: icmp_seq=1 Time to live exceeded"
        val parsed = TracerouteParser.parsePingOutput(output, "8.8.8.8")
        assertEquals("10.0.0.1", parsed.ip)
        assertTrue(parsed.ttlExceeded)
    }

    @Test
    fun backboneAsnTagsForCn2Cmi9929AndCloudflare() {
        assertTrue(BackboneTagger.tagsFor(4809, "CN2", "China Telecom").any { it.contains("CN2") })
        assertTrue(BackboneTagger.tagsFor(9929, "China Unicom", null).any { it.contains("9929") })
        assertTrue(BackboneTagger.tagsFor(58453, "China Mobile International", "CMI").any { it.contains("CMI") })
        assertTrue(BackboneTagger.tagsFor(58807, null, null).any { it.contains("CMI") })
        assertTrue(BackboneTagger.tagsFor(2914, "NTT America", "NTT").any { it.contains("NTT") })
        assertTrue(BackboneTagger.tagsFor(1299, "Arelion", "Telia").any { it.contains("Arelion") || it.contains("Telia") })
        assertTrue(BackboneTagger.tagsFor(174, "Cogent Communications", null).any { it.contains("Cogent") })
        assertTrue(BackboneTagger.tagsFor(13335, "Cloudflare, Inc.", "Cloudflare").any { it.contains("Cloudflare") })
        assertTrue(BackboneTagger.tagsFor(4134, "ChinaNet", "China Telecom").isNotEmpty())
        assertTrue(BackboneTagger.tagsFor(15169, "Google LLC", "Google").any { it.contains("Google") })
        assertTrue(BackboneTagger.tagsFor(64500, "Some Random ISP", "Example").isEmpty())
    }
}
