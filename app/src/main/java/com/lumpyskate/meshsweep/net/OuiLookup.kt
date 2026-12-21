package com.lumpyskate.meshsweep.net

object OuiLookup {

    private val prefixes: Map<String, String> = mapOf(
        "74:83:C2" to "Ubiquiti Inc.",
        "F0:9F:C2" to "Ubiquiti Inc.",
        "24:5A:4C" to "Ubiquiti Inc.",
        "68:D7:9A" to "Ubiquiti Inc.",
        "DC:9F:DB" to "Ubiquiti Inc.",
        "50:C7:BF" to "TP-Link Technologies",
        "B0:4E:26" to "TP-Link Technologies",
        "98:DA:C4" to "TP-Link Technologies",
        "C0:06:C3" to "TP-Link Technologies",
        "EC:08:6B" to "TP-Link Technologies",
        "04:D4:C4" to "ASUSTek Computer",
        "30:85:A9" to "ASUSTek Computer",
        "2C:FD:A1" to "ASUSTek Computer",
        "A0:04:60" to "Netgear Inc.",
        "28:80:88" to "Netgear Inc.",
        "C4:04:15" to "Netgear Inc.",
        "20:4C:03" to "HPE Aruba Networking",
        "94:B4:0F" to "HPE Aruba Networking",
        "6C:F3:7F" to "HPE Aruba Networking",
        "00:18:0A" to "Cisco Meraki",
        "E0:CB:BC" to "Cisco Systems",
        "88:15:44" to "Cisco Meraki",
        "C4:10:8A" to "Ruckus Wireless",
        "58:B6:33" to "Ruckus Wireless",
        "48:8F:5A" to "MikroTik",
        "DC:2C:6E" to "MikroTik",
        "68:57:2D" to "Amazon eero",
        "F4:F5:E8" to "Google LLC",
        "3C:28:6D" to "Google LLC",
        "58:EF:68" to "Linksys LLC",
        "FC:F5:28" to "Zyxel Communications",
        "90:6C:AC" to "Fortinet Inc.",
        "94:83:C4" to "GL.iNet",
        "D8:0D:17" to "D-Link Corporation",
        "A8:6E:84" to "FRITZ! / AVM GmbH",
        "80:AF:CA" to "Shenzhen Cudy Technology",
        "D4:53:83" to "Tenda Technology",
        "00:EB:D8" to "Mercusys Technologies",
        "00:11:32" to "Synology Inc.",
        "24:5E:BE" to "QNAP Systems",
        "B8:27:EB" to "Raspberry Pi Foundation",
        "DC:A6:32" to "Raspberry Pi Trading",
        "D8:3A:DD" to "Raspberry Pi Trading",
        "00:15:5D" to "Microsoft Hyper-V",
        "52:54:00" to "QEMU / KVM Virtual",
        "A4:83:E7" to "Apple Inc.",
        "F0:18:98" to "Apple Inc.",
        "3C:06:30" to "Apple Inc.",
        "D4:5D:64" to "Intel Corporate",
        "48:A4:72" to "Intel Corporate",
        "8C:EC:4B" to "Dell Inc.",
        "38:2C:4A" to "Samsung Electronics",
        "00:E0:4C" to "Realtek Semiconductor",
        "E8:D8:D1" to "HP Inc.",
        "48:A6:B8" to "Sonos Inc.",
        "00:17:88" to "Signify (Philips Hue)",
        "30:AE:A4" to "Espressif Inc.",
        "24:0A:C4" to "Espressif Inc.",
        "18:B4:30" to "Google Nest",
        "34:3E:A4" to "Ring LLC",
        "B4:FB:E4" to "Ubiquiti UniFi Protect",
        "C0:56:E3" to "Hikvision Digital",
        "3C:6A:A7" to "LG Electronics",
        "00:04:4B" to "NVIDIA Corporation"
    )

    fun resolveVendor(mac: String?): String {
        if (mac.isNullOrBlank()) return "Unavailable"
        val clean = mac.uppercase().filter { it.isDigit() || it in 'A'..'F' }
        if (clean.length < 6) return "Unknown vendor"
        val prefix = "${clean.substring(0, 2)}:${clean.substring(2, 4)}:${clean.substring(4, 6)}"
        prefixes[prefix]?.let { return it }

        // Retry with locally-administered bit cleared (0x02) for virtual AP radios
        val firstByte = clean.substring(0, 2).toIntOrNull(16) ?: return "Unknown vendor"
        if ((firstByte and 0x02) != 0) {
            val universal = (firstByte and 0xFD).toString(16).uppercase().padStart(2, '0')
            val altPrefix = "$universal:${clean.substring(2, 4)}:${clean.substring(4, 6)}"
            prefixes[altPrefix]?.let { return it }
            return "Locally administered MAC"
        }
        return "Unknown vendor"
    }

    fun allEntries(): List<Pair<String, String>> = prefixes.entries.map { it.key to it.value }

    fun search(query: String): List<Pair<String, String>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return allEntries()
        val lower = trimmed.lowercase()
        val hex = trimmed.uppercase().filter { it.isDigit() || it in 'A'..'F' }
        return allEntries().filter { (prefix, vendor) ->
            prefix.lowercase().contains(lower) ||
                vendor.lowercase().contains(lower) ||
                (hex.length >= 2 && prefix.replace(":", "").startsWith(hex.take(6)))
        }
    }
}
