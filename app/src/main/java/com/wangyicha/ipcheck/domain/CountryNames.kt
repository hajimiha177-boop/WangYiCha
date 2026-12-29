package com.wangyicha.ipcheck.domain

object CountryNames {
    private val zh = mapOf(
        "CN" to "中国",
        "HK" to "中国香港",
        "MO" to "中国澳门",
        "TW" to "中国台湾",
        "US" to "美国",
        "JP" to "日本",
        "KR" to "韩国",
        "SG" to "新加坡",
        "GB" to "英国",
        "DE" to "德国",
        "FR" to "法国",
        "NL" to "荷兰",
        "RU" to "俄罗斯",
        "CA" to "加拿大",
        "AU" to "澳大利亚",
        "IN" to "印度",
        "BR" to "巴西",
        "IT" to "意大利",
        "ES" to "西班牙",
        "SE" to "瑞典",
        "CH" to "瑞士",
        "IE" to "爱尔兰",
        "FI" to "芬兰",
        "NO" to "挪威",
        "DK" to "丹麦",
        "PL" to "波兰",
        "TR" to "土耳其",
        "AE" to "阿联酋",
        "SA" to "沙特阿拉伯",
        "TH" to "泰国",
        "VN" to "越南",
        "MY" to "马来西亚",
        "ID" to "印度尼西亚",
        "PH" to "菲律宾",
        "NZ" to "新西兰",
        "MX" to "墨西哥",
        "ZA" to "南非",
        "AR" to "阿根廷",
        "UA" to "乌克兰",
        "CZ" to "捷克",
        "AT" to "奥地利",
        "BE" to "比利时",
        "PT" to "葡萄牙",
        "RO" to "罗马尼亚",
        "HU" to "匈牙利",
        "IL" to "以色列",
        "LU" to "卢森堡",
        "BG" to "保加利亚",
        "KH" to "柬埔寨",
        "LA" to "老挝",
        "MM" to "缅甸",
        "BD" to "孟加拉国",
        "PK" to "巴基斯坦",
        "KZ" to "哈萨克斯坦",
        "NG" to "尼日利亚",
        "EG" to "埃及",
        "CL" to "智利",
        "CO" to "哥伦比亚",
        "PE" to "秘鲁",
    )

    private val englishToCode = mapOf(
        "china" to "CN",
        "hong kong" to "HK",
        "macao" to "MO",
        "macau" to "MO",
        "taiwan" to "TW",
        "united states" to "US",
        "united states of america" to "US",
        "usa" to "US",
        "japan" to "JP",
        "korea" to "KR",
        "south korea" to "KR",
        "republic of korea" to "KR",
        "singapore" to "SG",
        "united kingdom" to "GB",
        "great britain" to "GB",
        "germany" to "DE",
        "france" to "FR",
        "netherlands" to "NL",
        "russia" to "RU",
        "russian federation" to "RU",
        "canada" to "CA",
        "australia" to "AU",
        "india" to "IN",
        "brazil" to "BR",
        "italy" to "IT",
        "spain" to "ES",
        "sweden" to "SE",
        "switzerland" to "CH",
        "ireland" to "IE",
        "finland" to "FI",
        "norway" to "NO",
        "denmark" to "DK",
        "poland" to "PL",
        "turkey" to "TR",
        "united arab emirates" to "AE",
        "saudi arabia" to "SA",
        "thailand" to "TH",
        "vietnam" to "VN",
        "viet nam" to "VN",
        "malaysia" to "MY",
        "indonesia" to "ID",
        "philippines" to "PH",
        "new zealand" to "NZ",
        "mexico" to "MX",
        "south africa" to "ZA",
    )

    private val chineseToCode = mapOf(
        "中国" to "CN",
        "中国香港" to "HK",
        "香港" to "HK",
        "中国澳门" to "MO",
        "澳门" to "MO",
        "中国台湾" to "TW",
        "台湾" to "TW",
        "美国" to "US",
        "日本" to "JP",
        "韩国" to "KR",
        "新加坡" to "SG",
        "英国" to "GB",
        "德国" to "DE",
        "法国" to "FR",
        "荷兰" to "NL",
        "俄罗斯" to "RU",
        "加拿大" to "CA",
        "澳大利亚" to "AU",
        "印度" to "IN",
    )

    private val mccToCode = mapOf(
        "460" to "CN",
        "461" to "CN",
        "454" to "HK",
        "455" to "MO",
        "466" to "TW",
        "310" to "US",
        "311" to "US",
        "312" to "US",
        "313" to "US",
        "314" to "US",
        "315" to "US",
        "316" to "US",
        "440" to "JP",
        "441" to "JP",
        "450" to "KR",
        "525" to "SG",
        "234" to "GB",
        "235" to "GB",
        "262" to "DE",
        "208" to "FR",
        "204" to "NL",
        "250" to "RU",
        "302" to "CA",
        "505" to "AU",
        "404" to "IN",
        "405" to "IN",
        "724" to "BR",
    )

    fun chineseName(codeOrName: String?): String? {
        if (codeOrName.isNullOrBlank()) return null
        val trimmed = codeOrName.trim()
        zh[trimmed.uppercase()]?.let { return it }
        val code = codeOf(trimmed) ?: return trimmed
        return zh[code] ?: trimmed
    }

    fun codeOf(country: String?): String? {
        if (country.isNullOrBlank()) return null
        val trimmed = country.trim()
        if (trimmed.length == 2 && trimmed.all { it in 'A'..'Z' || it in 'a'..'z' }) return trimmed.uppercase()
        chineseToCode[trimmed]?.let { return it }
        englishToCode[trimmed.lowercase()]?.let { return it }
        return null
    }

    fun flagEmoji(countryCode: String?): String {
        val code = countryCode?.trim()?.uppercase().orEmpty()
        if (code.length != 2 || code.any { it !in 'A'..'Z' }) return "🏳️"
        val first = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun countryFromMcc(mcc: String?): String? {
        if (mcc.isNullOrBlank()) return null
        return mccToCode[mcc.take(3)]
    }

    fun timezoneCountryGuess(timezone: String?): String? {
        if (timezone.isNullOrBlank()) return null
        val tz = timezone.trim()
        return when {
            tz.startsWith("Asia/Shanghai") || tz.startsWith("Asia/Chongqing") ||
                tz.startsWith("Asia/Harbin") || tz.startsWith("Asia/Urumqi") ||
                tz == "PRC" -> "CN"
            tz.startsWith("Asia/Hong_Kong") -> "HK"
            tz.startsWith("Asia/Macau") -> "MO"
            tz.startsWith("Asia/Taipei") -> "TW"
            tz.startsWith("America/") -> "US"
            tz.startsWith("Asia/Tokyo") -> "JP"
            tz.startsWith("Asia/Seoul") -> "KR"
            tz.startsWith("Asia/Singapore") -> "SG"
            tz.startsWith("Europe/London") -> "GB"
            tz.startsWith("Europe/Berlin") -> "DE"
            tz.startsWith("Australia/") -> "AU"
            else -> null
        }
    }
}
