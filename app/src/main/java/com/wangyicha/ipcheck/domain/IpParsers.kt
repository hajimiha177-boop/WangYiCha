package com.wangyicha.ipcheck.domain

import org.json.JSONObject

object IpParsers {

    fun parsePlainIp(source: String, scope: ProbeScope, body: String, latencyMs: Long?): SourceIntel {
        val ip = IpAddressUtils.extractIp(body)
        return if (ip == null) {
            SourceIntel(source, scope, latencyMs = latencyMs, error = "未能解析 IP", rawSnippet = body.take(180))
        } else {
            SourceIntel(source, scope, ip = ip, latencyMs = latencyMs, rawSnippet = body.take(180))
        }
    }

    fun parseIpIpNet(body: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.DOMESTIC): SourceIntel {
        val ip = IpAddressUtils.extractIp(body)
        if (ip == null) {
            return SourceIntel("myip.ipip.net", scope, latencyMs = latencyMs, error = "ipip 响应无 IP", rawSnippet = body.take(180))
        }
        // 当前 IP：1.2.3.4  来自于：中国 广东 深圳  电信
        val from = body.substringAfter("来自于：", missingDelimiterValue = "")
            .ifBlank { body.substringAfter("来自于:", missingDelimiterValue = "") }
            .trim()
        val parts = from.split(Regex("\\s+")).filter { it.isNotBlank() }
        val country = parts.getOrNull(0)
        val region = parts.getOrNull(1)
        val city = parts.getOrNull(2)
        val isp = parts.drop(3).joinToString(" ").ifBlank { parts.lastOrNull()?.takeIf { parts.size >= 2 && it != country } }
        return SourceIntel(
            source = "myip.ipip.net",
            scope = scope,
            ip = ip,
            country = country,
            countryCode = CountryNames.codeOf(country),
            region = region,
            city = city,
            isp = isp,
            organization = isp,
            latencyMs = latencyMs,
            rawSnippet = body.take(180),
        )
    }

    fun parseCipCc(body: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.DOMESTIC, source: String = "cip.cc"): SourceIntel {
        val ip = Regex("""IP\s*:\s*([0-9a-fA-F:.]+)""").find(body)?.groupValues?.getOrNull(1)
            ?: IpAddressUtils.extractIp(body)
        if (ip == null) {
            return SourceIntel(source, scope, latencyMs = latencyMs, error = "cip.cc 响应无 IP", rawSnippet = body.take(180))
        }
        val address = Regex("""地址\s*:\s*(.+)""").find(body)?.groupValues?.getOrNull(1)?.trim()
        val isp = Regex("""运营商\s*:\s*(.+)""").find(body)?.groupValues?.getOrNull(1)?.trim()
        val addrParts = address?.split(Regex("\\s+"))?.filter { it.isNotBlank() }.orEmpty()
        val country = addrParts.getOrNull(0)
        val region = addrParts.getOrNull(1)
        val city = addrParts.drop(2).joinToString(" ").ifBlank { null }
        val data3 = Regex("""数据三\s*:\s*(.+)""").find(body)?.groupValues?.getOrNull(1)
        val orgEn = data3?.substringAfter("|")?.trim()
        return SourceIntel(
            source = source,
            scope = scope,
            ip = ip,
            country = country,
            countryCode = CountryNames.codeOf(country),
            region = region,
            city = city,
            isp = isp,
            organization = orgEn ?: isp,
            latencyMs = latencyMs,
            rawSnippet = body.take(180),
        )
    }

    fun parseOray(body: String, latencyMs: Long?): SourceIntel =
        parsePlainIp("ddns.oray.com", ProbeScope.DOMESTIC, body, latencyMs)

    fun parseCloudflareTrace(body: String, latencyMs: Long?): SourceIntel {
        val map = body.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
            .toMap()
        val ip = map["ip"]
        if (ip.isNullOrBlank()) {
            return SourceIntel(
                "cloudflare-trace",
                ProbeScope.INTERNATIONAL,
                latencyMs = latencyMs,
                error = "Cloudflare trace 无 IP",
                rawSnippet = body.take(180),
            )
        }
        val loc = map["loc"]
        return SourceIntel(
            source = "cloudflare-trace",
            scope = ProbeScope.INTERNATIONAL,
            ip = ip,
            countryCode = loc,
            country = loc,
            latencyMs = latencyMs,
            rawSnippet = body.take(180),
        )
    }

    fun parseIpApiCom(json: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.INTERNATIONAL): SourceIntel {
        return try {
            val obj = JSONObject(json)
            if (obj.optString("status") != "success") {
                return SourceIntel("ip-api.com", scope, latencyMs = latencyMs, error = obj.optString("message", "查询失败"))
            }
            val asField = obj.optString("as")
            val asn = AsnParser.parseAsn(asField)
            val asOrg = AsnParser.parseOrgFromAsField(asField)
            val hosting = obj.optBoolean("hosting", false)
            val mobile = obj.optBoolean("mobile", false)
            val proxy = obj.optBoolean("proxy", false)
            val type = when {
                mobile -> IpType.MOBILE
                hosting -> IpType.DATACENTER
                else -> null
            }
            SourceIntel(
                source = "ip-api.com",
                scope = scope,
                ip = obj.optString("query").ifBlank { null },
                country = obj.optString("country").ifBlank { null },
                countryCode = obj.optString("countryCode").ifBlank { null },
                region = obj.optString("regionName").ifBlank { null },
                city = obj.optString("city").ifBlank { null },
                timezone = obj.optString("timezone").ifBlank { null },
                isp = obj.optString("isp").ifBlank { null },
                organization = obj.optString("org").ifBlank { asOrg },
                asn = asn,
                asnOrg = asOrg,
                hostname = obj.optString("reverse").ifBlank { null },
                ipTypeHint = type,
                risk = RiskFlags(proxy = proxy, hosting = hosting, mobile = mobile, vpn = proxy && hosting),
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("ip-api.com", scope, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseIpWhoIs(json: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.INTERNATIONAL): SourceIntel {
        return try {
            val obj = JSONObject(json)
            if (!obj.optBoolean("success", true) && obj.has("success")) {
                return SourceIntel("ipwho.is", scope, latencyMs = latencyMs, error = obj.optString("message", "查询失败"))
            }
            val conn = obj.optJSONObject("connection")
            val tz = obj.optJSONObject("timezone")
            val security = obj.optJSONObject("security")
            val typeStr = conn?.optString("type").orEmpty().lowercase()
            val type = when (typeStr) {
                "hosting" -> IpType.DATACENTER
                "isp" -> IpType.RESIDENTIAL
                "business" -> IpType.BUSINESS
                "mobile" -> IpType.MOBILE
                else -> null
            }
            val asn = conn?.optInt("asn")?.takeIf { it > 0 } ?: AsnParser.parseAsn(conn?.optString("asn"))
            SourceIntel(
                source = "ipwho.is",
                scope = scope,
                ip = obj.optString("ip").ifBlank { null },
                country = obj.optString("country").ifBlank { null },
                countryCode = obj.optString("country_code").ifBlank { null },
                region = obj.optString("region").ifBlank { null },
                city = obj.optString("city").ifBlank { null },
                timezone = tz?.optString("id")?.ifBlank { null },
                isp = conn?.optString("isp")?.ifBlank { null },
                organization = conn?.optString("org")?.ifBlank { null },
                asn = asn,
                asnOrg = conn?.optString("org")?.ifBlank { null },
                ipTypeHint = type,
                risk = RiskFlags(
                    proxy = security?.optBoolean("proxy") == true,
                    vpn = security?.optBoolean("vpn") == true,
                    tor = security?.optBoolean("tor") == true,
                    hosting = security?.optBoolean("hosting") == true || type == IpType.DATACENTER,
                    mobile = type == IpType.MOBILE,
                ),
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("ipwho.is", scope, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseIpApiIs(json: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.INTERNATIONAL): SourceIntel {
        return try {
            val obj = JSONObject(json)
            if (obj.optBoolean("error", false)) {
                return SourceIntel("ipapi.is", scope, latencyMs = latencyMs, error = obj.optString("message", "查询失败"))
            }
            val asnField = obj.opt("asn")
            var asn: Int? = null
            var asnOrg: String? = null
            when (asnField) {
                is JSONObject -> {
                    asn = asnField.optInt("asn").takeIf { it > 0 }
                    asnOrg = asnField.optString("org").ifBlank { null }
                }
                is String -> {
                    asn = AsnParser.parseAsn(asnField)
                    asnOrg = AsnParser.parseOrgFromAsField(asnField)
                }
                is Number -> asn = asnField.toInt()
            }
            val company = obj.opt("company")
            val companyName = when (company) {
                is JSONObject -> company.optString("name").ifBlank { null }
                is String -> company.ifBlank { null }
                else -> null
            }
            val companyType = when (company) {
                is JSONObject -> company.optString("type")
                else -> ""
            }.lowercase()
            val location = obj.optJSONObject("location")
            val country = obj.optString("country").ifBlank { location?.optString("country") }.orEmpty().ifBlank { null }
            val countryCode = obj.optString("cc").ifBlank {
                obj.optString("country_code").ifBlank { location?.optString("country_code").orEmpty() }
            }.ifBlank { CountryNames.codeOf(country) }
            val type = when {
                obj.optBoolean("is_mobile") -> IpType.MOBILE
                obj.optBoolean("is_datacenter") || companyType == "hosting" -> IpType.DATACENTER
                companyType == "isp" -> IpType.RESIDENTIAL
                companyType == "business" -> IpType.BUSINESS
                else -> null
            }
            SourceIntel(
                source = "ipapi.is",
                scope = scope,
                ip = obj.optString("ip").ifBlank { null },
                country = country,
                countryCode = countryCode,
                region = obj.optString("region").ifBlank { location?.optString("state") }?.ifBlank { null },
                city = obj.optString("city").ifBlank { location?.optString("city") }?.ifBlank { null },
                timezone = obj.optString("timezone").ifBlank { location?.optString("timezone") }?.ifBlank { null },
                isp = companyName ?: asnOrg,
                organization = companyName ?: asnOrg,
                asn = asn,
                asnOrg = asnOrg ?: companyName,
                hostname = obj.optString("hostname").ifBlank { null },
                ipTypeHint = type,
                nativeCountryCode = when (asnField) {
                    is JSONObject -> asnField.optString("country").ifBlank { null }?.uppercase()
                    else -> null
                },
                risk = RiskFlags(
                    proxy = obj.optBoolean("is_proxy"),
                    vpn = obj.optBoolean("is_vpn"),
                    tor = obj.optBoolean("is_tor"),
                    hosting = obj.optBoolean("is_datacenter") || companyType == "hosting",
                    abuse = obj.optBoolean("is_abuser"),
                    crawler = obj.optBoolean("is_crawler"),
                    mobile = obj.optBoolean("is_mobile"),
                ),
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("ipapi.is", scope, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseIpInfo(json: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.INTERNATIONAL): SourceIntel {
        return try {
            val obj = JSONObject(json)
            if (obj.has("error")) {
                return SourceIntel("ipinfo.io", scope, latencyMs = latencyMs, error = obj.optJSONObject("error")?.optString("message") ?: "查询失败")
            }
            val org = obj.optString("org")
            SourceIntel(
                source = "ipinfo.io",
                scope = scope,
                ip = obj.optString("ip").ifBlank { null },
                country = obj.optString("country").ifBlank { null },
                countryCode = obj.optString("country").ifBlank { null },
                region = obj.optString("region").ifBlank { null },
                city = obj.optString("city").ifBlank { null },
                timezone = obj.optString("timezone").ifBlank { null },
                isp = AsnParser.parseOrgFromAsField(org) ?: org.ifBlank { null },
                organization = AsnParser.parseOrgFromAsField(org) ?: org.ifBlank { null },
                asn = AsnParser.parseAsn(org),
                asnOrg = AsnParser.parseOrgFromAsField(org),
                hostname = obj.optString("hostname").ifBlank { null },
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("ipinfo.io", scope, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseGeoJs(json: String, latencyMs: Long?, scope: ProbeScope = ProbeScope.INTERNATIONAL): SourceIntel {
        return try {
            val obj = JSONObject(json)
            val org = obj.optString("organization")
            SourceIntel(
                source = "geojs.io",
                scope = scope,
                ip = obj.optString("ip").ifBlank { null },
                country = obj.optString("country").ifBlank { null },
                countryCode = obj.optString("country_code").ifBlank { null },
                region = obj.optString("region").ifBlank { null },
                city = obj.optString("city").ifBlank { null },
                timezone = obj.optString("timezone").ifBlank { null },
                isp = obj.optString("organization_name").ifBlank { AsnParser.parseOrgFromAsField(org) },
                organization = obj.optString("organization_name").ifBlank { AsnParser.parseOrgFromAsField(org) },
                asn = obj.optInt("asn").takeIf { it > 0 } ?: AsnParser.parseAsn(org),
                asnOrg = obj.optString("organization_name").ifBlank { AsnParser.parseOrgFromAsField(org) },
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("geojs.io", scope, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseProxyCheck(json: String, queriedIp: String?, latencyMs: Long?): SourceIntel {
        return try {
            val obj = JSONObject(json)
            if (obj.optString("status") != "ok" && obj.optString("status") != "warning") {
                return SourceIntel("proxycheck.io", ProbeScope.LOOKUP, ip = queriedIp, latencyMs = latencyMs, error = obj.optString("message", "proxycheck 失败"))
            }
            val key = queriedIp ?: obj.keys().asSequence().firstOrNull { it != "status" && it != "message" }
            val node = key?.let { obj.optJSONObject(it) }
                ?: return SourceIntel("proxycheck.io", ProbeScope.LOOKUP, ip = queriedIp, latencyMs = latencyMs, error = "无节点数据")
            val type = node.optString("type").lowercase()
            val proxyYes = node.optString("proxy").equals("yes", true)
            val ipType = when (type) {
                "residential" -> IpType.RESIDENTIAL
                "wireless", "mobile" -> IpType.MOBILE
                "business" -> IpType.BUSINESS
                "hosting", "compromised server" -> IpType.DATACENTER
                "vpn" -> IpType.DATACENTER
                else -> null
            }
            SourceIntel(
                source = "proxycheck.io",
                scope = ProbeScope.LOOKUP,
                ip = key,
                country = node.optString("country").ifBlank { null },
                countryCode = node.optString("isocode").ifBlank { null },
                region = node.optString("region").ifBlank { null },
                city = node.optString("city").ifBlank { null },
                timezone = node.optString("timezone").ifBlank { null },
                isp = node.optString("provider").ifBlank { null },
                organization = node.optString("organisation").ifBlank { node.optString("provider") }.ifBlank { null },
                asn = AsnParser.parseAsn(node.optString("asn")),
                asnOrg = node.optString("provider").ifBlank { null },
                ipTypeHint = ipType,
                risk = RiskFlags(
                    proxy = proxyYes || type == "proxy" || type == "vpn" || type == "tor",
                    vpn = type == "vpn" || (proxyYes && type.contains("vpn")),
                    tor = type == "tor",
                    hosting = type == "hosting" || type == "compromised server",
                    abuse = node.optInt("risk") >= 66,
                    mobile = type == "wireless" || type == "mobile",
                ),
                riskScoreHint = node.optInt("risk").takeIf { node.has("risk") },
                latencyMs = latencyMs,
                rawSnippet = json.take(180),
            )
        } catch (e: Exception) {
            SourceIntel("proxycheck.io", ProbeScope.LOOKUP, ip = queriedIp, latencyMs = latencyMs, error = e.message ?: "JSON 解析失败")
        }
    }

    fun parseIpify(json: String, latencyMs: Long?, source: String, scope: ProbeScope): SourceIntel {
        return try {
            val ip = JSONObject(json).optString("ip").ifBlank { IpAddressUtils.extractIp(json) }
            if (ip.isNullOrBlank()) {
                SourceIntel(source, scope, latencyMs = latencyMs, error = "ipify 无 IP")
            } else {
                SourceIntel(source, scope, ip = ip, latencyMs = latencyMs, rawSnippet = json.take(180))
            }
        } catch (_: Exception) {
            parsePlainIp(source, scope, json, latencyMs)
        }
    }
}
