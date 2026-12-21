package com.lumpyskate.meshsweep.net

import android.content.Context
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.lumpyskate.meshsweep.data.WifiContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address

class WifiContextProvider(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _contextFlow = MutableStateFlow<WifiContext?>(null)
    val contextFlow: StateFlow<WifiContext?> = _contextFlow.asStateFlow()

    private var isRegistered = false

    private val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                updateFromNetwork(network, caps, fromLocationCallback = true)
            }
            override fun onLinkPropertiesChanged(network: Network, props: LinkProperties) {
                connectivityManager.getNetworkCapabilities(network)?.let {
                    updateFromNetwork(network, it, propsOverride = props, fromLocationCallback = false)
                }
            }
            override fun onLost(network: Network) {
                _contextFlow.value = null
            }
        }
    } else {
        object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                updateFromNetwork(network, caps, fromLocationCallback = true)
            }
            override fun onLost(network: Network) {
                _contextFlow.value = null
            }
        }
    }

    fun start() {
        if (isRegistered) return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
            isRegistered = true
        }
        refreshSnapshot()
    }

    fun stop() {
        if (!isRegistered) return
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        isRegistered = false
    }

    /**
     * Re-registers the FLAG_INCLUDE_LOCATION_INFO callback so Android immediately
     * delivers an unredacted WifiInfo after permissions or Location are turned on.
     */
    fun restart() {
        stop()
        start()
    }

    fun isLocationEnabled(): Boolean = locationManager.isLocationEnabled

    fun refreshSnapshot() {
        val network = connectivityManager.activeNetwork ?: return
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return
        updateFromNetwork(network, caps, fromLocationCallback = false)
    }

    @Suppress("DEPRECATION")
    private fun updateFromNetwork(
        network: Network,
        caps: NetworkCapabilities,
        propsOverride: LinkProperties? = null,
        fromLocationCallback: Boolean = false
    ) {
        val callbackWifi = caps.transportInfo as? WifiInfo
        val legacyWifi = runCatching { wifiManager.connectionInfo }.getOrNull()
        val wifiInfo = callbackWifi ?: legacyWifi ?: return
        val linkProps = propsOverride ?: connectivityManager.getLinkProperties(network) ?: return

        val ipv4Link = linkProps.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return
        val deviceIp = ipv4Link.address.hostAddress ?: return
        val prefixLength = ipv4Link.prefixLength
        val gatewayIp = linkProps.routes
            .firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress ?: deriveGatewayFallback(deviceIp)

        val candidateBssids = listOfNotNull(callbackWifi?.bssid, legacyWifi?.bssid)
            .map { it.trim().uppercase() }
        val resolvedBssid = candidateBssids.firstOrNull { !isRedacted(it) }
            ?: _contextFlow.value?.bssid?.takeIf { !isRedacted(it) && !fromLocationCallback }
            ?: REDACTED_BSSID

        val candidateSsids = listOfNotNull(callbackWifi?.ssid, legacyWifi?.ssid)
            .map { it.removeSurrounding("\"").trim() }
        val resolvedSsid = candidateSsids.firstOrNull { isValidSsid(it) }
            ?: _contextFlow.value?.ssid?.takeIf { isValidSsid(it) && !fromLocationCallback }
            ?: "<unknown ssid>"

        val redacted = isRedacted(resolvedBssid)

        _contextFlow.value = WifiContext(
            ssid = resolvedSsid,
            bssid = resolvedBssid,
            deviceIp = deviceIp,
            gatewayIp = gatewayIp,
            prefixLength = prefixLength,
            netmask = prefixToNetmask(prefixLength),
            frequencyMhz = if (wifiInfo.frequency > 0) wifiInfo.frequency else (legacyWifi?.frequency ?: 0),
            linkSpeedMbps = if (wifiInfo.linkSpeed > 0) wifiInfo.linkSpeed else (legacyWifi?.linkSpeed ?: 0),
            rssiDbm = wifiInfo.rssi,
            isBssidRedacted = redacted
        )
    }

    private fun isRedacted(bssid: String): Boolean =
        bssid.isBlank() || bssid.equals(REDACTED_BSSID, ignoreCase = true) || bssid == "00:00:00:00:00:00"

    private fun isValidSsid(ssid: String): Boolean =
        ssid.isNotBlank() && !ssid.equals("<unknown ssid>", ignoreCase = true) && !ssid.equals("0x", ignoreCase = true)

    private fun deriveGatewayFallback(ip: String): String {
        val parts = ip.split(".")
        return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.1" else "0.0.0.0"
    }

    private fun prefixToNetmask(prefix: Int): String {
        val mask = if (prefix <= 0) 0 else -1 shl (32 - prefix)
        return listOf(24, 16, 8, 0).joinToString(".") { shift -> ((mask ushr shift) and 0xFF).toString() }
    }

    companion object {
        const val REDACTED_BSSID = "02:00:00:00:00:00"
    }
}
