package com.lumpyskate.meshsweep.data

enum class BssidMatchKind { EXACT, NEAR_RADIO, HEURISTIC_AP, NONE }

enum class MacSource { IP_NEIGH, NETBIOS, HTTP_BANNER, UPNP, MDNS, SSDP, UNAVAILABLE }

enum class DeviceCategory(val label: String) {
    ROUTER_AP("Router / AP"),
    GATEWAY("Gateway"),
    WEB_SERVER("Web Server"),
    SERVER_NAS("Server / NAS"),
    PC_WORKSTATION("PC / Workstation"),
    PHONE_TABLET("Phone / Tablet"),
    CAMERA_MEDIA("Camera / Media"),
    PRINTER("Printer"),
    IOT_SMART("IoT / Smart"),
    SELF("This Device"),
    UNKNOWN("Unknown")
}

data class OpenPort(
    val port: Int,
    val service: String,
    val protocol: String = "TCP"
)

data class BssidMatchResult(
    val kind: BssidMatchKind,
    val label: String,
    val explanation: String,
    val score: Int
)

data class WifiContext(
    val ssid: String,
    val bssid: String,
    val deviceIp: String,
    val gatewayIp: String,
    val prefixLength: Int,
    val netmask: String,
    val frequencyMhz: Int,
    val linkSpeedMbps: Int,
    val rssiDbm: Int,
    val isBssidRedacted: Boolean
)

data class DiscoveredHost(
    val ip: String,
    val hostname: String,
    val mac: String?,
    val macSource: MacSource,
    val vendor: String,
    val latencyMs: Long,
    val isGateway: Boolean,
    val isSelf: Boolean,
    val openPorts: List<OpenPort>,
    val match: BssidMatchResult,
    val httpBanner: String? = null,
    val category: DeviceCategory = DeviceCategory.UNKNOWN
)
