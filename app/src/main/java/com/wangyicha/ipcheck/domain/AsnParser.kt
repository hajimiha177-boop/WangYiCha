package com.wangyicha.ipcheck.domain

object AsnParser {
    private val asRegex = Regex("""(?i)\bAS\s*(\d{1,10})\b""")
    private val leadingNumber = Regex("""^\s*(\d{1,10})\b""")

    fun parseAsn(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        asRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        leadingNumber.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return text.trim().toIntOrNull()
    }

    fun parseOrgFromAsField(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val cleaned = text.replace(asRegex, "").trim().trim('-', ',', '|')
        return cleaned.ifBlank { null }
    }

    fun formatAsn(asn: Int?, org: String?): String {
        val left = asn?.let { "AS$it" } ?: "ASN 未知"
        val right = org?.takeIf { it.isNotBlank() } ?: "组织未知"
        return "$left · $right"
    }
}
