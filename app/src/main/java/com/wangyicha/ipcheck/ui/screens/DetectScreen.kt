package com.wangyicha.ipcheck.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wangyicha.ipcheck.AppUiState
import com.wangyicha.ipcheck.ui.components.CopyableIpRow
import com.wangyicha.ipcheck.ui.components.IntelSummaryBlock
import com.wangyicha.ipcheck.ui.components.PurityGauge
import com.wangyicha.ipcheck.ui.components.SectionCard
import com.wangyicha.ipcheck.ui.components.StatusDot

@Composable
fun DetectScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onCopy: (String) -> Unit,
    onCopyReport: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("网易查", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "IP 纯净度 · 运营商 · 国家与组织 · 中转路径",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.lastUpdated?.let {
                    Text("最近检测 $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (state.loading) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text("正在并发探测国内外出口与 IP 情报…")
                    }
                }
            }
        }
        state.error?.let { err ->
            item {
                SectionCard {
                    Text(err, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onRefresh) { Text("重新检测") }
                }
            }
        }
        item {
            SectionCard {
                Text("当前出口 IP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                CopyableIpRow("IPv4", state.ipv4, onCopy)
                CopyableIpRow("IPv6", state.ipv6 ?: "未获得（当前网络可能无 IPv6）", onCopy)
            }
        }
        state.purity?.let { purity ->
            item {
                SectionCard {
                    Text("IP 纯净度", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    PurityGauge(purity)
                    Spacer(Modifier.height(12.dp))
                    purity.factors.filter { it.label != "基础分" && it.label != "分数边界" }.forEach { factor ->
                        val sign = if (factor.delta > 0) "+" else ""
                        Text("· ${factor.label}（$sign${factor.delta}） ${factor.detail}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        state.intel?.let { intel ->
            item {
                SectionCard {
                    Text("归属与线路", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    IntelSummaryBlock(intel, onCopy)
                }
            }
        }
        state.environment?.let { env ->
            item {
                SectionCard {
                    Text("环境一致性简检", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    env.findings.forEach { finding ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatusDot(finding.consistent)
                            Column {
                                Text(finding.title, fontWeight = FontWeight.Medium)
                                Text(finding.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onRefresh, modifier = Modifier.weight(1f), enabled = !state.loading && !state.refreshing) {
                    Text(if (state.refreshing) "检测中…" else "重新检测")
                }
                OutlinedButton(onClick = onCopyReport, modifier = Modifier.weight(1f)) {
                    Text("复制完整报告")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
