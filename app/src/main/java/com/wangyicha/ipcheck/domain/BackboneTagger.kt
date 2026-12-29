package com.wangyicha.ipcheck.domain

object BackboneTagger {
    private val asnTags = mapOf(
        4809 to "CN2 GIA / 电信 CN2",
        4134 to "ChinaNet 163 骨干",
        4812 to "中国电信上海骨干",
        23764 to "CTG / 电信国际",
        9929 to "联通 9929 / CUII",
        4837 to "联通 169 骨干",
        10099 to "联通国际 CUII",
        58453 to "移动 CMI",
        58807 to "移动 CMI",
        9808 to "移动 CMNET",
        56048 to "移动国际",
        4538 to "中国教育网 CERNET",
        7497 to "中国科技网 CSTNET",
        2914 to "NTT",
        4713 to "NTT",
        1299 to "Arelion / Telia",
        174 to "Cogent",
        13335 to "Cloudflare",
        15169 to "Google",
        3356 to "Lumen / Level3",
        3257 to "GTT",
        3491 to "PCCW",
        6453 to "Tata",
        6939 to "Hurricane Electric",
        7473 to "Singtel",
        6762 to "Telecom Italia Sparkle",
        12956 to "Telefonica",
        5511 to "Orange",
        701 to "Verizon",
        7018 to "AT&T",
        3320 to "Deutsche Telekom",
        4637 to "Telstra",
        7474 to "Singtel Optus",
        9304 to "HGC",
        9269 to "HKBN",
        4760 to "HKT",
        4515 to "PCCW Mobile / HKT",
    )

    private val keywordTags = listOf(
        "cn2 gia" to "CN2 GIA / 电信 CN2",
        "cn2" to "CN2 / 电信 CN2",
        "chinatelecom next carrier network" to "CN2 GIA / 电信 CN2",
        "cmi" to "移动 CMI",
        "china mobile international" to "移动 CMI",
        "9929" to "联通 9929 / CUII",
        "china unicom industrial" to "联通 9929 / CUII",
        "ntt" to "NTT",
        "telia" to "Arelion / Telia",
        "arelion" to "Arelion / Telia",
        "cogent" to "Cogent",
        "cloudflare" to "Cloudflare",
        "level 3" to "Lumen / Level3",
        "level3" to "Lumen / Level3",
        "lumen" to "Lumen / Level3",
        "pccw" to "PCCW",
        "tata communications" to "Tata",
        "hurricane electric" to "Hurricane Electric",
    )

    fun tagsFor(asn: Int?, organization: String?, isp: String?): List<String> {
        val tags = linkedSetOf<String>()
        asn?.let { asnTags[it]?.let(tags::add) }
        val blob = listOfNotNull(organization, isp).joinToString(" ").lowercase()
        keywordTags.forEach { (keyword, tag) ->
            if (blob.contains(keyword)) tags += tag
        }
        return tags.toList()
    }

    fun isBackbone(tags: List<String>): Boolean = tags.isNotEmpty()
}
