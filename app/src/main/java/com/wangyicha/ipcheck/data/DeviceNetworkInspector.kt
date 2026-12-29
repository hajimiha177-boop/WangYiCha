package com.wangyicha.ipcheck.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import com.wangyicha.ipcheck.domain.CountryNames
import com.wangyicha.ipcheck.domain.DeviceNetworkSnapshot
import java.net.NetworkInterface
import java.util.Locale
import java.util.TimeZone

class DeviceNetworkInspector(private val context: Context) {

    fun snapshot(): DeviceNetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        var vpnActive = false
        var networkType = "未知网络"
        val active = cm.activeNetwork
        val activeCaps = active?.let { cm.getNetworkCapabilities(it) }
        val networks = buildList {
            active?.let { add(it) }
            // allNetworks is deprecated but still the most compatible way to inspect VPN on API 26+
            @Suppress("DEPRECATION")
            cm.allNetworks.forEach { if (it != active) add(it) }
        }
        if (activeCaps != null) {
            networkType = when {
                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> cellularLabel()
                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
                activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "其他网络"
            }
        }
        networks.forEach { network ->
            val caps = cm.getNetworkCapabilities(network) ?: return@forEach
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) vpnActive = true
        }
        val vpnInterface = findVpnInterface()
        if (vpnInterface != null) vpnActive = true

        val dns = mutableListOf<String>()
        val link = active?.let { cm.getLinkProperties(it) }
        link?.dnsServers?.forEach { dns += it.hostAddress ?: it.hostName }

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val operator = tm?.simOperator?.takeIf { it.length >= 3 } ?: tm?.networkOperator?.takeIf { it.length >= 3 }
        val mcc = operator?.take(3)
        val locale = Locale.getDefault()
        val proxyHost = System.getProperty("http.proxyHost")?.takeIf { it.isNotBlank() }

        return DeviceNetworkSnapshot(
            networkType = networkType,
            vpnActive = vpnActive,
            vpnInterface = vpnInterface,
            dnsServers = dns.distinct(),
            systemTimezone = TimeZone.getDefault().id,
            systemLocale = locale.toLanguageTag().ifBlank { locale.toString() },
            simMcc = mcc,
            simCountryGuess = CountryNames.countryFromMcc(mcc),
            httpProxyHost = proxyHost,
        )
    }

    private fun cellularLabel(): String {
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            @Suppress("DEPRECATION")
            val type = tm.networkType
            when (type) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                else -> "移动网络"
            }
        } catch (_: Exception) {
            "移动网络"
        }
    }

    private fun findVpnInterface(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .map { it.name }
                .firstOrNull { name ->
                    val n = name.lowercase()
                    n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("pptp") || n.startsWith("wg")
                }
        } catch (_: Exception) {
            null
        }
    }
}
