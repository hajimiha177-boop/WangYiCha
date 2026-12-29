package com.wangyicha.ipcheck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wangyicha.ipcheck.AppUiState
import com.wangyicha.ipcheck.domain.AsnParser
import com.wangyicha.ipcheck.domain.ProbeScope
import com.wangyicha.ipcheck.domain.RelayKind
import com.wangyicha.ipcheck.ui.components.SectionCard
import com.wangyicha.ipcheck.ui.theme.ScoreAmber
import com.wangyicha.ipcheck.ui.theme.ScoreGreen
import com.wangyicha.ipcheck.ui.theme.ScoreRed

@Composable
fun RelayScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onTargetChange: (String) -> Unit,
    onTrace: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("IP 中转路径", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("对比国内直连视角与国际落地出口，并尝试逐跳追踪骨干线路。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            val relay = state.relay
            SectionCard {
                Text("中转判定", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val kind = relay?.kind ?: RelayKind.UNKNOWN
                Text(kind.labelZh, style = MaterialTheme.typography.headlineMedium, color = relayColor(kind), fontWeight = FontWeight.Bold)
                Text(relay?.summary ?: "完成一次检测后显示判定结果", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                relay?.reasons?.forEach { Text("· $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
        item {
            SectionCard {
                Text("可视化中转流程", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                FlowNode(
                    title = "本机设备",
                    lines = listOf(
                        "网络类型：${state.device?.networkType ?: "检测中"}",
                        "系统 VPN 隧道：${if (state.device?.vpnActive == true) "已开启" else "未开启"}",
                        state.device?.vpnInterface?.let { "隧道接口：$it" } ?: "未发现 tun/ppp/wg 接口",
                    ),
                )
                FlowArrow()
                val domesticProbe = state.probes.firstOrNull { it.scope == ProbeScope.DOMESTIC && it.ip != null }
                FlowNode(
                    title = "国内 / 直连视角 IP",
                    lines = listOf(
                        "IP：${state.relay?.domesticIp ?: domesticProbe?.ip ?: "未获得"}",
                        "国家/地区：${state.relay?.domesticCountry ?: domesticProbe?.country ?: "未知"}",
                        "运营商：${domesticProbe?.isp ?: "见总览页合并结果"}",
                        "所属组织：${domesticProbe?.organization ?: "—"}",
                        "延迟：${domesticProbe?.latencyMs?.let { "${it}ms" } ?: "—"}",
                    ),
                )
                FlowArrow(badge = state.relay?.kind?.labelZh ?: "等待判定")
                FlowNode(
                    title = "国际最终落地 IP",
                    lines = listOf(
                        "IP：${state.relay?.internationalIp ?: state.ipv4 ?: "未获得"}",
                        "国家/地区：${state.intel?.countryZh ?: state.relay?.internationalCountry ?: "未知"}",
                        "运营商：${state.intel?.isp ?: "未知"}",
                        "所属组织：${AsnParser.formatAsn(state.intel?.asn, state.intel?.asnOrg ?: state.intel?.organization)}",
                        "纯净度：${state.purity?.let { "${it.score} / ${it.grade.label}" } ?: "—"}",
                    ),
                    emphasize = true,
                )
            }
        }
        item {
            SectionCard {
                Text("多端入口 / 出口对比", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.probes.isEmpty()) {
                    Text("暂无探测结果", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.probes.forEach { probe ->
                    val scope = if (probe.scope == ProbeScope.DOMESTIC) "国内" else "国际"
                    Text(
                        "$scope · ${probe.name}    ${probe.ip ?: probe.error ?: "失败"}    ${probe.latencyMs?.let { "${it}ms" } ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onRefresh, enabled = !state.loading && !state.refreshing) { Text("重新对比出口") }
            }
        }
        item {
            SectionCard {
                Text("中转路由追踪", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("对目标逐跳增加 TTL，识别 CN2 GIA、9929、CMI、NTT、Arelion、Cogent、Cloudflare 等常见骨干。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1.1.1.1" to "Cloudflare", "8.8.8.8" to "Google", "223.5.5.5" to "阿里 DNS").forEach { (ip, label) ->
                        FilterChip(
                            selected = state.tracerouteTarget == ip,
                            onClick = { onTargetChange(ip); onTrace(ip) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.tracerouteTarget,
                    onValueChange = onTargetChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("自定义 IP 或域名") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onTrace(state.tracerouteTarget) }, enabled = !state.tracerouteLoading) {
                    Text(if (state.tracerouteLoading) "追踪中…" else "开始中转路由追踪")
                }
                if (state.tracerouteLoading) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("正在逐跳探测并查询每一跳的国家、运营商与 ASN…")
                    }
                }
            }
        }
        state.traceroute?.let { trace ->
            item {
                SectionCard {
                    Text("追踪结果：${trace.target} → ${trace.resolvedIp ?: "未解析"}", fontWeight = FontWeight.Bold)
                    if (trace.fallbackUsed) {
                        Spacer(Modifier.height(8.dp))
                        Text(trace.fallbackNote ?: "已降级为延迟探测。", color = ScoreAmber)
                    } else if (!trace.fallbackNote.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(trace.fallbackNote, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(trace.hops) { hop ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hop.backboneTags.isNotEmpty()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${hop.ttl}",
                                color = if (hop.backboneTags.isNotEmpty()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(hop.ip ?: "* 超时或无响应", fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(
                                    hop.latencyMs?.let { "${it} ms" },
                                    hop.country,
                                    hop.isp,
                                    hop.asn?.let { "AS$it" },
                                    hop.organization,
                                ).joinToString(" · ").ifBlank { "等待补充情报" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hop.backboneTags.isNotEmpty()) {
                                Text(
                                    "骨干/中转：${hop.backboneTags.joinToString("、")}",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
            if (trace.latencySamples.isNotEmpty()) {
                item {
                    SectionCard {
                        Text("多地区 HTTPS 延迟", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        trace.latencySamples.forEach { sample ->
                            Text(
                                "${sample.name}  ${if (sample.ok) "${sample.latencyMs}ms" else sample.error ?: "失败"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun FlowNode(title: String, lines: List<String>, emphasize: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (emphasize) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            )
            .padding(14.dp),
    ) {
        Text(title, fontWeight = FontWeight.Bold)
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun FlowArrow(badge: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("↓", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        if (badge != null) {
            Text(
                badge,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun relayColor(kind: RelayKind) = when (kind) {
    RelayKind.DIRECT -> ScoreGreen
    RelayKind.PROXY_VPN, RelayKind.SPLIT -> ScoreAmber
    RelayKind.MULTI_EXIT -> ScoreRed
    RelayKind.UNKNOWN -> ScoreAmber
}
