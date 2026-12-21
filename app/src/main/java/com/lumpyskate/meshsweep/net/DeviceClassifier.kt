package com.lumpyskate.meshsweep.net

import com.lumpyskate.meshsweep.data.BssidMatchKind
import com.lumpyskate.meshsweep.data.DeviceCategory
import com.lumpyskate.meshsweep.data.OpenPort

object DeviceClassifier {

    fun classify(
        isSelf: Boolean,
        isGateway: Boolean,
        matchKind: BssidMatchKind,
        openPorts: List<OpenPort>,
        vendor: String,
        hostname: String,
        httpBanner: String?
    ): DeviceCategory {
        if (isSelf) return DeviceCategory.SELF
        if (matchKind != BssidMatchKind.NONE) return DeviceCategory.ROUTER_AP
        if (isGateway) return DeviceCategory.GATEWAY

        val ports = openPorts.map { it.port }.toSet()
        val haystack = buildString {
            append(hostname)
            append(' ')
            append(vendor)
            if (!httpBanner.isNullOrBlank()) {
                append(' ')
                append(httpBanner)
            }
        }.lowercase()

        fun hasAny(vararg terms: String): Boolean = terms.any { haystack.contains(it) }

        val hasWeb = ports.any { it in setOf(80, 443, 8080, 8443, 3000, 5000, 5001) }

        if (9100 in ports || hasAny("printer", "laserjet", "officejet", "brother", "epson", "canon")) {
            return DeviceCategory.PRINTER
        }

        if (
            554 in ports ||
            1400 in ports ||
            hasAny(
                "cam", "nvr", "dvr", "hikvision", "dahua", "reolink", "ring",
                "sonos", "chromecast", "appletv", "roku", "firetv", "airplay",
                "media", "smart-tv", "tv"
            )
        ) {
            return DeviceCategory.CAMERA_MEDIA
        }

        if (
            1883 in ports ||
            6053 in ports ||
            hasAny("esp", "tuya", "shelly", "hue", "philips", "aqara", "thermostat", "ecobee", "smart", "iot", "sensor", "plug")
        ) {
            return DeviceCategory.IOT_SMART
        }

        if (
            (445 in ports && (22 in ports || 5000 in ports || 5001 in ports)) ||
            hasAny("synology", "qnap", "truenas", "freenas", "unraid", "nas", "proxmox", "ubuntu", "debian", "linux", "server")
        ) {
            return DeviceCategory.SERVER_NAS
        }

        if (
            62078 in ports ||
            hasAny("iphone", "ipad", "pixel", "galaxy", "android", "oneplus", "xiaomi", "phone", "tablet")
        ) {
            return DeviceCategory.PHONE_TABLET
        }

        if (
            445 in ports ||
            hasAny("macbook", "imac", "desktop", "laptop", "workstation", "windows", "win-", "dell", "lenovo", "thinkpad", "surface", "intel")
        ) {
            return DeviceCategory.PC_WORKSTATION
        }

        if (
            (53 in ports && hasWeb) ||
            hasAny(
                "router", "gateway", "openwrt", "mikrotik", "ubiquiti", "unifi",
                "cudy", "tp-link", "netgear", "linksys", "eero", "tenda",
                "mercusys", "aruba", "cisco", "ruckus", "zyxel", "mesh", "ap-", "-ap"
            )
        ) {
            return DeviceCategory.ROUTER_AP
        }

        if (hasWeb) return DeviceCategory.WEB_SERVER
        if (22 in ports) return DeviceCategory.SERVER_NAS

        return DeviceCategory.UNKNOWN
    }
}
