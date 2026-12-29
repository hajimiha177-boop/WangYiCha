package com.wangyicha.ipcheck.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wangyicha.ipcheck.AppUiState
import com.wangyicha.ipcheck.ui.components.IntelSummaryBlock
import com.wangyicha.ipcheck.ui.components.PurityGauge
import com.wangyicha.ipcheck.ui.components.SectionCard

@Composable
fun LookupScreen(
    state: AppUiState,
    onQueryChange: (String) -> Unit,
    onLookup: () -> Unit,
    onCopy: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("查询任意 IP / 域名", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("支持 IPv4、IPv6 与域名。将并发查询纯净度、类型、运营商、国家与组织/ASN。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SectionCard {
                OutlinedTextField(
                    value = state.lookup.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("例如 8.8.8.8 或 dns.google") },
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = onLookup, enabled = !state.lookup.loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.lookup.loading) "查询中…" else "一键查询")
                }
                if (state.lookup.loading) {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator()
                }
                state.lookup.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        state.lookup.resolvedIp?.let { ip ->
            item {
                SectionCard {
                    Text("解析结果", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(ip, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        state.lookup.purity?.let { purity ->
            item {
                SectionCard {
                    Text("纯净度评分", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    PurityGauge(purity)
                    Spacer(Modifier.height(8.dp))
                    purity.factors.filter { it.label != "基础分" }.forEach { factor ->
                        val sign = if (factor.delta > 0) "+" else ""
                        Text("· ${factor.label}（$sign${factor.delta}） ${factor.detail}")
                    }
                }
            }
        }
        state.lookup.intel?.let { intel ->
            item {
                SectionCard {
                    Text("情报详情", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    IntelSummaryBlock(intel, onCopy)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
