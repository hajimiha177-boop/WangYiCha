package com.wangyicha.ipcheck

import com.wangyicha.ipcheck.domain.IntelMerger
import com.wangyicha.ipcheck.domain.IpParsers
import com.wangyicha.ipcheck.domain.IpType
import com.wangyicha.ipcheck.domain.ProbeScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersAndMergeTest {

    @Test
    fun parseIpIpNetExtractsIspAndLocation() {
        val body = "当前 IP：61.135.169.121  来自于：中国 北京 北京  联通"
        val parsed = IpParsers.parseIpIpNet(body, 32)
        assertTrue(parsed.success)
        assertEquals("61.135.169.121", parsed.ip)
        assertEquals("中国", parsed.country)
        assertEquals("CN", parsed.countryCode)
        assertEquals("北京", parsed.region)
        assertEquals("联通", parsed.isp)
    }

    @Test
    fun parseCipCcReadsChineseIsp() {
        val body = """
            IP	: 8.8.8.8
            地址	: 美国 加利福尼亚州 圣克拉拉
            运营商	: 谷歌公司DNS服务器

            数据二	: 美国 加利福尼亚州 圣克拉拉 | 谷歌公司DNS服务器

            数据三	: United States California | Google LLC
        """.trimIndent()
        val parsed = IpParsers.parseCipCc(body, 40)
        assertEquals("8.8.8.8", parsed.ip)
        assertEquals("美国", parsed.country)
        assertEquals("谷歌公司DNS服务器", parsed.isp)
        assertEquals("Google LLC", parsed.organization)
    }

    @Test
    fun parseCloudflareTraceAndPlainIp() {
        val trace = """
            fl=1290f66
            ip=1.2.3.4
            loc=US
            colo=SJC
        """.trimIndent()
        val parsed = IpParsers.parseCloudflareTrace(trace, 18)
        assertEquals("1.2.3.4", parsed.ip)
        assertEquals("US", parsed.countryCode)

        val oray = IpParsers.parseOray("Current IP Address: 9.9.9.9\n", 12)
        assertEquals("9.9.9.9", oray.ip)
        val plain = IpParsers.parsePlainIp("ip.3322.net", ProbeScope.DOMESTIC, "8.8.4.4\n", 9)
        assertEquals("8.8.4.4", plain.ip)
    }

    @Test
    fun parseIpApiComMapsHostingProxyAndAsn() {
        val json = """
            {"status":"success","country":"美国","countryCode":"US","regionName":"弗吉尼亚","city":"阿什本",
             "timezone":"America/New_York","isp":"Amazon Technologies Inc.","org":"AWS EC2 (us-east-1)",
             "as":"AS14618 Amazon.com, Inc.","asname":"AMAZON-AES","mobile":false,"proxy":false,"hosting":true,
             "query":"3.41.220.99"}
        """.trimIndent()
        val parsed = IpParsers.parseIpApiCom(json, 50)
        assertTrue(parsed.success)
        assertEquals(14618, parsed.asn)
        assertEquals("Amazon.com, Inc.", parsed.asnOrg)
        assertEquals("Amazon Technologies Inc.", parsed.isp)
        assertTrue(parsed.risk.hosting)
        assertEquals(IpType.DATACENTER, parsed.ipTypeHint)
    }

    @Test
    fun parseIpWhoIsAndIpApiIsAndIpInfo() {
        val who = IpParsers.parseIpWhoIs(
            """
            {"ip":"8.8.8.8","success":true,"country":"United States","country_code":"US","region":"California",
             "city":"San Jose","connection":{"asn":15169,"org":"Google LLC","isp":"Google LLC","type":"hosting"},
             "timezone":{"id":"America/Los_Angeles"}}
            """.trimIndent(),
            20,
        )
        assertEquals(15169, who.asn)
        assertEquals("Google LLC", who.isp)
        assertEquals(IpType.DATACENTER, who.ipTypeHint)

        val apiIs = IpParsers.parseIpApiIs(
            """
            {"ip":"8.8.8.8","hostname":"dns.google","company":"Google LLC","asn":"AS15169 Google LLC",
             "city":"Mountain View","region":"California","country":"United States","timezone":"America/Los_Angeles",
             "is_proxy":false,"is_vpn":false,"is_tor":false,"is_datacenter":true,"is_abuser":false,"is_crawler":true,"is_mobile":false}
            """.trimIndent(),
            22,
        )
        assertEquals(15169, apiIs.asn)
        assertTrue(apiIs.risk.crawler)
        assertTrue(apiIs.risk.hosting)

        val info = IpParsers.parseIpInfo(
            """{"ip":"8.8.8.8","city":"Mountain View","region":"California","country":"US","org":"AS15169 Google LLC","timezone":"America/Los_Angeles"}""",
            19,
        )
        assertEquals(15169, info.asn)
        assertEquals("Google LLC", info.organization)
    }

    @Test
    fun parseProxyCheckRiskFlags() {
        val json = """
            {"status":"ok","1.2.3.4":{"asn":"AS9009","provider":"M247","organisation":"M247","country":"Germany",
             "isocode":"DE","region":"Hesse","city":"Frankfurt","timezone":"Europe/Berlin","proxy":"yes","type":"VPN","risk":73}}
        """.trimIndent()
        val parsed = IpParsers.parseProxyCheck(json, "1.2.3.4", 30)
        assertTrue(parsed.risk.proxy)
        assertTrue(parsed.risk.vpn)
        assertEquals(73, parsed.riskScoreHint)
        assertEquals(9009, parsed.asn)
    }

    @Test
    fun mergePrefersRicherIspAndUnionsRiskFlags() {
        val sources = listOf(
            IpParsers.parseIpIpNet("当前 IP：8.8.8.8  来自于：美国 加利福尼亚 圣何塞  Google", 10),
            IpParsers.parseIpApiCom(
                """{"status":"success","country":"United States","countryCode":"US","regionName":"California","city":"Ashburn",
                   "timezone":"America/New_York","isp":"Google LLC","org":"Google Public DNS","as":"AS15169 Google LLC",
                   "mobile":false,"proxy":true,"hosting":true,"query":"8.8.8.8"}""",
                11,
            ),
            IpParsers.parseIpWhoIs(
                """{"ip":"8.8.8.8","success":true,"country":"United States","country_code":"US","region":"California","city":"San Jose",
                   "connection":{"asn":15169,"org":"Google LLC","isp":"Google LLC","type":"hosting"},
                   "timezone":{"id":"America/Los_Angeles"}}""",
                12,
            ),
            IpParsers.parseIpInfo(
                """{"ip":"8.8.8.8","city":"Mountain View","region":"California","country":"US","org":"AS15169 Google LLC","timezone":"America/Los_Angeles"}""",
                13,
            ),
            IpParsers.parseIpApiIs(
                """{"ip":"8.8.8.8","company":"Google LLC","asn":"AS15169 Google LLC","country":"United States","city":"Mountain View",
                   "is_crawler":true,"is_datacenter":true}""",
                14,
            ),
        )
        val merged = IntelMerger.merge(sources, preferredIp = "8.8.8.8")
        assertNotNull(merged)
        merged!!
        assertEquals("8.8.8.8", merged.ip)
        assertEquals("US", merged.countryCode)
        assertEquals("Google LLC", merged.isp)
        assertEquals(15169, merged.asn)
        assertTrue(merged.organization!!.contains("Google") || merged.asnOrg!!.contains("Google"))
        assertEquals(IpType.DATACENTER, merged.ipType)
        assertTrue(merged.risk.hosting)
        assertTrue(merged.risk.proxy)
        assertTrue(merged.risk.crawler)
        assertTrue(merged.sourcesUsed.contains("ip-api.com"))
        assertTrue(merged.sourceCount >= 4)
    }

    @Test
    fun mergeResidentialChinaTelecom() {
        val sources = listOf(
            IpParsers.parseIpIpNet("当前 IP：61.135.169.125  来自于：中国 北京 北京  电信", 20),
            IpParsers.parseCipCc(
                """
                IP	: 61.135.169.125
                地址	: 中国 北京 北京
                运营商	: 电信
                数据三	: China Beijing | ChinaNet
                """.trimIndent(),
                21,
            ),
            IpParsers.parseIpWhoIs(
                """{"ip":"61.135.169.125","success":true,"country":"China","country_code":"CN","region":"Beijing","city":"Beijing",
                   "connection":{"asn":4134,"org":"ChinaNet","isp":"China Telecom","type":"isp"},
                   "timezone":{"id":"Asia/Shanghai"}}""",
                22,
            ),
        )
        val merged = IntelMerger.merge(sources)!!
        assertEquals("CN", merged.countryCode)
        assertEquals("中国", merged.countryZh)
        assertTrue(merged.isp!!.contains("电信") || merged.isp!!.contains("Telecom") || merged.isp == "China Telecom")
        assertEquals(4134, merged.asn)
        assertEquals(IpType.RESIDENTIAL, merged.ipType)
        assertFalse(merged.risk.hosting)
    }
}
