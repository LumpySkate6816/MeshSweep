package com.lumpyskate.meshsweep.net

import com.lumpyskate.meshsweep.data.BssidMatchKind
import com.lumpyskate.meshsweep.data.BssidMatchResult
import com.lumpyskate.meshsweep.data.OpenPort
import kotlin.math.abs

object BssidMatcher {

    private val routerKeywords = listOf(
        "cudy", "openwrt", "luci", "router", "access point", "extender", "repeater",
        "mesh", "unifi", "ubnt", "omada", "deco", "tp-link", "tplink", "mercusys",
        "asus", "netgear", "orbi", "aruba", "meraki", "ruckus", "mikrotik", "fritz",
        "d-link", "dlink", "zyxel", "tenda", "gl.inet", "eero", "linksys", "gateway"
    )

    fun evaluate(connectedBssid: String, hostMac: String?): BssidMatchResult {
        if (hostMac.isNullOrBlank() || connectedBssid == WifiContextProvider.REDACTED_BSSID) {
            return BssidMatchResult(
                kind = BssidMatchKind.NONE,
                label = "No match",
                explanation = "BSSID or host MAC is unavailable.",
                score = 0
            )
        }

        val bBytes = parseBytes(connectedBssid) ?: return noMatch()
        val hBytes = parseBytes(hostMac) ?: return noMatch()

        // Tier 1: Exact 6-byte match
        if (bBytes.contentEquals(hBytes)) {
            return BssidMatchResult(
                kind = BssidMatchKind.EXACT,
                label = "Exact MAC Match",
                explanation = "All 6 octets match the connected Wi-Fi BSSID.",
                score = 100
            )
        }

        // Tier 2: Near-MAC / Same-AP Radio Match (2.4 / 5 / 6 GHz virtual BSSIDs)
        val middleMatch = bBytes[1] == hBytes[1] && bBytes[2] == hBytes[2] &&
            bBytes[3] == hBytes[3] && bBytes[4] == hBytes[4]
        val byte0Xor = bBytes[0] xor hBytes[0]
        val localBitFlipped = byte0Xor == 0x02
        val byte0Close = byte0Xor == 0 || localBitFlipped || (bBytes[0] and 0xFC) == (hBytes[0] and 0xFC)
        val lastDelta = abs(bBytes[5] - hBytes[5])

        if (middleMatch && byte0Close && lastDelta <= 16) {
            val detail = buildString {
                append("Octets 1-4 match")
                if (localBitFlipped) append("; locally-administered bit toggled (+0x02)")
                if (lastDelta > 0) append("; last octet shifted by $lastDelta")
            }
            return BssidMatchResult(
                kind = BssidMatchKind.NEAR_RADIO,
                label = "Same-AP Radio Match",
                explanation = detail,
                score = (96 - lastDelta - if (localBitFlipped) 4 else 0).coerceAtLeast(74)
            )
        }

        return noMatch()
    }

    /**
     * Tier 3 non-root fallback: when Android 11+ hides the kernel ARP table,
     * score devices using active HTTP/SSDP banners, BSSID vendor keywords, and
     * classic AP/router port signatures (DNS 53 + HTTP/HTTPS 80/443).
     */
    fun evaluateOrHeuristic(
        connectedBssid: String,
        hostMac: String?,
        openPorts: List<OpenPort>,
        httpBanner: String?,
        hostname: String,
        isGateway: Boolean,
        isSelf: Boolean
    ): BssidMatchResult {
        val macResult = evaluate(connectedBssid, hostMac)
        if (macResult.kind != BssidMatchKind.NONE) return macResult
        if (isSelf) return macResult

        val bssidVendor = OuiLookup.resolveVendor(connectedBssid).lowercase()
        val vendorTokens = bssidVendor.split(Regex("""[\s,/().]+"""))
            .filter { it.length >= 4 && it !in listOf("shenzhen", "technology", "technologies", "inc", "corp", "corporate", "systems", "wireless", "communications", "unknown", "vendor", "locally", "administered") }

        val fingerprintText = listOfNotNull(httpBanner, hostname).joinToString(" ").lowercase()
        val portSet = openPorts.map { it.port }.toSet()

        var score = 0
        val reasons = mutableListOf<String>()

        if (vendorTokens.any { fingerprintText.contains(it) }) {
            score += 55
            reasons.add("banner matches BSSID vendor ($bssidVendor)")
        }

        val hitKeyword = routerKeywords.firstOrNull { fingerprintText.contains(it) }
        if (hitKeyword != null) {
            score += 30
            reasons.add("detected '$hitKeyword'")
        }

        val hasDns = 53 in portSet
        val hasWeb = 80 in portSet || 443 in portSet || 8080 in portSet || 8443 in portSet
        val hasSsh = 22 in portSet

        if (hasDns && hasWeb) {
            score += 30
            reasons.add("DNS (53) + Web admin open")
        } else if (hasWeb && hasSsh) {
            score += 15
            reasons.add("SSH + Web admin open")
        }

        // Slightly favor dedicated APs over the ISP gateway when both advertise router services
        if (!isGateway && score >= 30) {
            score += 10
        }

        if (score >= 40) {
            return BssidMatchResult(
                kind = BssidMatchKind.HEURISTIC_AP,
                label = "Likely Access Point",
                explanation = "Android hid ARP MACs; matched via ${reasons.joinToString(" · ")}.",
                score = score.coerceAtMost(90)
            )
        }

        return macResult
    }

    private fun parseBytes(mac: String): IntArray? {
        val hex = mac.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        if (hex.length != 12) return null
        return IntArray(6) { idx -> hex.substring(idx * 2, idx * 2 + 2).toInt(16) }
    }

    private fun noMatch() = BssidMatchResult(
        kind = BssidMatchKind.NONE,
        label = "No match",
        explanation = "Different radio signature.",
        score = 0
    )
}
