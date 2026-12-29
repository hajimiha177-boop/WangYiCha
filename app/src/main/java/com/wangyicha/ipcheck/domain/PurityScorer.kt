package com.wangyicha.ipcheck.domain

object PurityScorer {

    fun gradeOf(score: Int): PurityGrade = when {
        score >= 90 -> PurityGrade.S
        score >= 80 -> PurityGrade.A
        score >= 65 -> PurityGrade.B
        score >= 45 -> PurityGrade.C
        else -> PurityGrade.D
    }

    fun score(intel: MergedIntel): PurityScore {
        val factors = mutableListOf<ScoreFactor>()
        var score = 78
        factors += ScoreFactor("基础分", 78, "以常见公网出口为起点，再按风险与属性加减分")

        when (intel.ipType) {
            IpType.RESIDENTIAL -> {
                score += 14
                factors += ScoreFactor("住宅家宽", 14, "住宅宽带通常更接近真实用户出口")
            }
            IpType.MOBILE -> {
                score += 8
                factors += ScoreFactor("移动宽带", 8, "移动网络出口常见，纯净度中上")
            }
            IpType.BUSINESS -> {
                score += 2
                factors += ScoreFactor("商业宽带", 2, "企业专线风险低于机房，但共享程度不一")
            }
            IpType.DATACENTER -> {
                score -= 26
                factors += ScoreFactor("机房数据中心", -26, "机房/云主机出口容易被识别为非住宅流量")
            }
            IpType.UNKNOWN -> {
                factors += ScoreFactor("类型待确认", 0, "未能明确判定 IP 类型，保持中性")
            }
        }

        if (intel.nativeKind == NativeKind.NATIVE) {
            score += 5
            factors += ScoreFactor("原生 IP", 5, "定位国家与注册/宣告属性一致")
        } else if (intel.nativeKind == NativeKind.BROADCAST) {
            score -= 12
            factors += ScoreFactor("广播 IP", -12, "IP 宣告地与定位国家不一致，常见于广播/中转资源")
        }

        if (intel.risk.tor) {
            score -= 42
            factors += ScoreFactor("Tor 出口", -42, "Tor 出口节点风险极高")
        }
        if (intel.risk.proxy) {
            score -= 20
            factors += ScoreFactor("代理 Proxy", -20, "被标记为代理出口")
        }
        if (intel.risk.vpn) {
            score -= 16
            factors += ScoreFactor("VPN", -16, "被标记为 VPN 出口")
        }
        if (intel.risk.abuse) {
            score -= 18
            factors += ScoreFactor("滥用记录", -18, "存在滥用或高风险评分")
        }
        if (intel.risk.crawler) {
            score -= 8
            factors += ScoreFactor("爬虫", -8, "被识别为爬虫或自动化流量来源")
        }
        if (intel.risk.hosting && intel.ipType != IpType.DATACENTER) {
            score -= 18
            factors += ScoreFactor("机房 Hosting", -18, "额外命中机房托管标记")
        }
        intel.riskScoreHint?.let { hint ->
            if (hint >= 66) {
                val delta = -((hint - 50) / 4).coerceAtMost(12)
                score += delta
                factors += ScoreFactor("第三方风险分", delta, "风险提示分 $hint，已计入扣分")
            } else if (hint in 1..20 && !intel.risk.anyRisk()) {
                score += 3
                factors += ScoreFactor("低风险提示", 3, "第三方风险分较低 ($hint)")
            }
        }
        if (!intel.risk.anyRisk() && intel.ipType == IpType.RESIDENTIAL) {
            score += 4
            factors += ScoreFactor("未见风险标记", 4, "未发现代理、VPN、Tor、机房、滥用或爬虫标记")
        }

        val clamped = score.coerceIn(0, 100)
        if (clamped != score) {
            factors += ScoreFactor("分数边界", clamped - score, "最终分数限制在 0–100")
        }
        return PurityScore(score = clamped, grade = gradeOf(clamped), factors = factors)
    }
}
