package com.wangyicha.ipcheck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wangyicha.ipcheck.domain.AsnParser
import com.wangyicha.ipcheck.domain.CountryNames
import com.wangyicha.ipcheck.domain.MergedIntel
import com.wangyicha.ipcheck.domain.PurityGrade
import com.wangyicha.ipcheck.domain.PurityScore
import com.wangyicha.ipcheck.ui.theme.ScoreAmber
import com.wangyicha.ipcheck.ui.theme.ScoreGreen
import com.wangyicha.ipcheck.ui.theme.ScoreRed

fun purityColor(score: Int): Color = when {
    score >= 80 -> ScoreGreen
    score >= 55 -> ScoreAmber
    else -> ScoreRed
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
fun CopyableIpRow(
    label: String,
    value: String?,
    onCopy: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !value.isNullOrBlank()) { value?.let(onCopy) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value ?: "未获得",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        if (!value.isNullOrBlank()) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = "复制$label", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun PurityGauge(score: PurityScore, modifier: Modifier = Modifier) {
    val color = purityColor(score.score)
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
            Canvas(Modifier.size(132.dp)) {
                val stroke = 14.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2, stroke / 2)
                drawArc(
                    color = color.copy(alpha = 0.18f),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = color,
                    startAngle = 140f,
                    sweepAngle = 260f * (score.score / 100f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${score.score}", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = color)
                Text("纯净度", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            GradeBadge(score.grade, color)
            Spacer(Modifier.height(8.dp))
            Text(
                gradeHint(score.grade),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun GradeBadge(grade: PurityGrade, color: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.16f)) {
        Text(
            "等级 ${grade.label}",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun gradeHint(grade: PurityGrade): String = when (grade) {
    PurityGrade.S -> "出口干净，接近优质住宅或低风险网络"
    PurityGrade.A -> "整体较好，适合大多数正常使用场景"
    PurityGrade.B -> "可用，但存在一定共享或属性扣分"
    PurityGrade.C -> "风险偏高，可能是机房、代理或广播资源"
    PurityGrade.D -> "高风险出口，建议谨慎用于账号或支付场景"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiskCapsules(intel: MergedIntel) {
    val labels = intel.risk.activeLabels()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TypeChip(intel.ipType.labelZh)
        TypeChip(intel.nativeKind.labelZh)
        if (labels.isEmpty()) {
            TypeChip("未见风险标记", MaterialTheme.colorScheme.primary)
        } else {
            labels.forEach { TypeChip(it, ScoreRed) }
        }
    }
}

@Composable
fun TypeChip(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(text) },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = color.copy(alpha = 0.12f),
            disabledLabelColor = color,
        ),
        border = null,
    )
}

@Composable
fun HighlightFact(label: String, value: String, emphasize: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                if (emphasize) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp),
            )
            .padding(14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = if (emphasize) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun IntelSummaryBlock(intel: MergedIntel, onCopy: (String) -> Unit) {
    val flag = CountryNames.flagEmoji(intel.countryCode)
    val countryLine = listOfNotNull(intel.countryZh, intel.country?.takeIf { it != intel.countryZh && it.length != 2 })
        .distinct()
        .joinToString(" / ")
        .ifBlank { "国家未知" }
    val place = listOfNotNull(intel.region, intel.city).joinToString(" · ").ifBlank { "地区未知" }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HighlightFact("所属国家 / 地区", "$flag  $countryLine")
        Text("$place    时区 ${intel.timezone ?: "未知"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        HighlightFact("IP 运营商（ISP）", intel.isp ?: "未知", emphasize = true)
        HighlightFact(
            "所属组织（Organization）与 ASN",
            AsnParser.formatAsn(intel.asn, intel.asnOrg ?: intel.organization),
            emphasize = true,
        )
        intel.hostname?.let { HighlightFact("主机名", it) }
        RiskCapsules(intel)
        Text(
            "点按 IP 可复制。情报来自 ${intel.sourcesUsed.joinToString("、").ifBlank { "多源接口" }}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable { onCopy(intel.ip) },
        )
    }
}

@Composable
fun StatusDot(ok: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .background(if (ok) ScoreGreen else ScoreAmber, CircleShape),
    )
}
