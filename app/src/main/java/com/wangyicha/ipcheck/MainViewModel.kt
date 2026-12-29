package com.wangyicha.ipcheck

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wangyicha.ipcheck.data.DeviceNetworkInspector
import com.wangyicha.ipcheck.data.IpProbeRepository
import com.wangyicha.ipcheck.domain.DeviceNetworkSnapshot
import com.wangyicha.ipcheck.domain.EnvironmentChecker
import com.wangyicha.ipcheck.domain.EnvironmentReport
import com.wangyicha.ipcheck.domain.FullReport
import com.wangyicha.ipcheck.domain.IntelMerger
import com.wangyicha.ipcheck.domain.IpAddressUtils
import com.wangyicha.ipcheck.domain.MergedIntel
import com.wangyicha.ipcheck.domain.ProbeEndpointResult
import com.wangyicha.ipcheck.domain.PurityScore
import com.wangyicha.ipcheck.domain.PurityScorer
import com.wangyicha.ipcheck.domain.RelayAssessment
import com.wangyicha.ipcheck.domain.RelayClassifier
import com.wangyicha.ipcheck.domain.ReportBuilder
import com.wangyicha.ipcheck.domain.TracerouteResult
import com.wangyicha.ipcheck.traceroute.TracerouteEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LookupUiState(
    val query: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val resolvedIp: String? = null,
    val intel: MergedIntel? = null,
    val purity: PurityScore? = null,
)

data class AppUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val lastUpdated: String? = null,
    val ipv4: String? = null,
    val ipv6: String? = null,
    val intel: MergedIntel? = null,
    val purity: PurityScore? = null,
    val relay: RelayAssessment? = null,
    val device: DeviceNetworkSnapshot? = null,
    val environment: EnvironmentReport? = null,
    val probes: List<ProbeEndpointResult> = emptyList(),
    val traceroute: TracerouteResult? = null,
    val tracerouteLoading: Boolean = false,
    val tracerouteTarget: String = "1.1.1.1",
    val lookup: LookupUiState = LookupUiState(),
    val snackbar: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = IpProbeRepository()
    private val inspector = DeviceNetworkInspector(application)
    private val tracerouteEngine = TracerouteEngine(repository)

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    init {
        refresh(initial = true)
    }

    fun refresh(initial: Boolean = false) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = initial || it.intel == null,
                    refreshing = !initial,
                    error = null,
                )
            }
            try {
                val device = inspector.snapshot()
                val bundle = repository.probeCurrentExit()
                val ipv4 = IntelMerger.majorityIp(bundle.international + bundle.domestic, com.wangyicha.ipcheck.domain.IpFamily.IPV4)
                    ?: bundle.intelSources.mapNotNull { it.ip }.firstOrNull { IpAddressUtils.isIpv4(it) }
                val ipv6 = bundle.ipv6
                    ?: IntelMerger.majorityIp(bundle.international, com.wangyicha.ipcheck.domain.IpFamily.IPV6)
                val mergedSources = bundle.intelSources + bundle.domestic + bundle.international
                val intel = IntelMerger.merge(mergedSources, preferredIp = ipv4)
                val purity = intel?.let { PurityScorer.score(it) }
                val domesticIps = bundle.domestic.mapNotNull { it.ip }
                val internationalIps = bundle.international.mapNotNull { it.ip }
                val domesticIntel = IntelMerger.merge(bundle.domestic)
                val internationalIntel = intel
                val relay = RelayClassifier.classify(
                    domesticIps = domesticIps,
                    internationalIps = internationalIps,
                    domesticCountry = domesticIntel?.countryZh ?: domesticIntel?.country,
                    internationalCountry = internationalIntel?.countryZh ?: internationalIntel?.country,
                    vpnActive = device.vpnActive,
                    proxyLikely = intel?.risk?.proxy == true || intel?.risk?.vpn == true,
                    systemHttpProxy = !device.httpProxyHost.isNullOrBlank(),
                )
                val environment = EnvironmentChecker.evaluate(intel, device)
                val probes = (bundle.domestic + bundle.international).map { repository.toEndpoint(it) }
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = if (intel == null) "未能获取出口 IP，请检查网络后重试" else null,
                        lastUpdated = stamp,
                        ipv4 = ipv4,
                        ipv6 = ipv6,
                        intel = intel,
                        purity = purity,
                        relay = relay,
                        device = device,
                        environment = environment,
                        probes = probes,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = e.message ?: "检测失败",
                    )
                }
            }
        }
    }

    fun updateLookupQuery(value: String) {
        _state.update { it.copy(lookup = it.lookup.copy(query = value, error = null)) }
    }

    fun lookup() {
        val query = _state.value.lookup.query.trim()
        if (!IpAddressUtils.isQueryableTarget(query)) {
            _state.update { it.copy(lookup = it.lookup.copy(error = "请输入合法的 IPv4、IPv6 或域名")) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(lookup = it.lookup.copy(loading = true, error = null)) }
            try {
                val result = repository.lookupTarget(query)
                if (result.resolvedIp == null) {
                    _state.update {
                        it.copy(lookup = it.lookup.copy(loading = false, error = result.error ?: "查询失败"))
                    }
                    return@launch
                }
                val intel = IntelMerger.merge(result.sources, preferredIp = result.resolvedIp)
                val purity = intel?.let { PurityScorer.score(it) }
                _state.update {
                    it.copy(
                        lookup = it.lookup.copy(
                            loading = false,
                            resolvedIp = result.resolvedIp,
                            intel = intel,
                            purity = purity,
                            error = if (intel == null) "已解析到 ${result.resolvedIp}，但情报源均未返回有效数据" else null,
                        ),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(lookup = it.lookup.copy(loading = false, error = e.message ?: "查询失败"))
                }
            }
        }
    }

    fun updateTracerouteTarget(value: String) {
        _state.update { it.copy(tracerouteTarget = value) }
    }

    fun runTraceroute(target: String = _state.value.tracerouteTarget) {
        val dest = target.trim().ifBlank { "1.1.1.1" }
        viewModelScope.launch {
            _state.update { it.copy(tracerouteLoading = true, tracerouteTarget = dest) }
            try {
                val result = tracerouteEngine.trace(dest)
                _state.update { it.copy(tracerouteLoading = false, traceroute = result) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        tracerouteLoading = false,
                        traceroute = TracerouteResult(
                            target = dest,
                            resolvedIp = null,
                            hops = emptyList(),
                            icmpAvailable = false,
                            fallbackUsed = true,
                            fallbackNote = "路由追踪出现异常，已避免崩溃。请改用多端出口对比结果。",
                            error = e.message,
                        ),
                    )
                }
            }
        }
    }

    fun buildReportText(): String {
        val s = _state.value
        return ReportBuilder.build(
            FullReport(
                generatedAt = s.lastUpdated ?: SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date()),
                intel = s.intel,
                purity = s.purity,
                ipv4 = s.ipv4,
                ipv6 = s.ipv6,
                relay = s.relay,
                device = s.device,
                environment = s.environment,
                probes = s.probes,
                traceroute = s.traceroute,
            ),
        )
    }

    fun showMessage(message: String) {
        _state.update { it.copy(snackbar = message) }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }
}
