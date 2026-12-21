package com.lumpyskate.meshsweep.net

import com.lumpyskate.meshsweep.data.DiscoveredHost
import com.lumpyskate.meshsweep.data.MacSource
import com.lumpyskate.meshsweep.data.OpenPort
import com.lumpyskate.meshsweep.data.WifiContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

class SubnetScannerEngine(
    private val maxConcurrency: Int = 32,
    private val connectTimeoutMs: Int = 240
) {

    val quickPorts = listOf(
        22 to "SSH",
        53 to "DNS",
        80 to "HTTP",
        443 to "HTTPS",
        445 to "SMB",
        554 to "RTSP",
        8080 to "HTTP-Proxy",
        62078 to "iphone-sync"
    )

    val extendedPorts = listOf(
        23 to "Telnet",
        1400 to "Sonos",
        1883 to "MQTT",
        3000 to "HTTP-Alt",
        5000 to "UPnP / NAS",
        5001 to "HTTPS NAS",
        6053 to "ESPHome",
        8443 to "Controller",
        9100 to "JetDirect"
    )

    suspend fun scanSubnet(
        wifi: WifiContext,
        overridePrefix: Int? = null,
        onProgress: (done: Int, total: Int, host: DiscoveredHost?) -> Unit
    ): List<DiscoveredHost> = coroutineScope {
        val ssdpHints = NeighborResolver.warmMulticastCaches()
        val activePrefix = (overridePrefix ?: wifi.prefixLength).coerceIn(16, 30)
        val hostIps = enumerateHosts(wifi.deviceIp, activePrefix)
        val semaphore = Semaphore(maxConcurrency.coerceIn(4, 64))
        val completed = AtomicInteger(0)

        val found = hostIps.map { ip ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val host = probeHost(ip, wifi, ssdpHints[ip])
                    val done = completed.incrementAndGet()
                    onProgress(done, hostIps.size, host)
                    host
                }
            }
        }.awaitAll().filterNotNull()

        // Re-read kernel neighbor cache once probes finish populating ARP entries
        val neighbors = NeighborResolver.readNeighborTable()
        found.map { host ->
            val neigh = neighbors[host.ip]
            val mac = neigh?.mac ?: host.mac
            val macSource = when {
                neigh != null -> neigh.source
                host.mac != null -> host.macSource
                else -> MacSource.UNAVAILABLE
            }
            val vendor = if (mac != null) OuiLookup.resolveVendor(mac) else "MAC hidden by Android"
            val match = BssidMatcher.evaluateOrHeuristic(
                connectedBssid = wifi.bssid,
                hostMac = mac,
                openPorts = host.openPorts,
                httpBanner = host.httpBanner,
                hostname = host.hostname,
                isGateway = host.isGateway,
                isSelf = host.isSelf
            )
            val category = DeviceClassifier.classify(
                isSelf = host.isSelf,
                isGateway = host.isGateway,
                matchKind = match.kind,
                openPorts = host.openPorts,
                vendor = vendor,
                hostname = host.hostname,
                httpBanner = host.httpBanner
            )
            host.copy(
                mac = mac,
                macSource = macSource,
                vendor = vendor,
                match = match,
                category = category
            )
        }.sortedWith(compareByDescending<DiscoveredHost> { it.match.score }.thenBy { ipToLong(it.ip) })
    }

    suspend fun probePorts(ip: String, ports: List<Pair<Int, String>>): List<OpenPort> =
        withContext(Dispatchers.IO) {
            ports.mapNotNull { (port, label) ->
                runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(ip, port), connectTimeoutMs)
                        OpenPort(port = port, service = label)
                    }
                }.getOrNull()
            }
        }

    private suspend fun probeHost(ip: String, wifi: WifiContext, ssdpHint: String?): DiscoveredHost? {
        val start = System.currentTimeMillis()
        val addr = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return null
        val reachable = runCatching { addr.isReachable(connectTimeoutMs) }.getOrDefault(false)
        val openPorts = probePorts(ip, quickPorts)

        if (!reachable && openPorts.isEmpty() && ssdpHint == null && ip != wifi.deviceIp && ip != wifi.gatewayIp) {
            return null
        }

        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        val rdns = runCatching {
            val resolved = addr.canonicalHostName
            if (resolved == ip) null else resolved
        }.getOrNull()

        val nbInfo = NeighborResolver.probeNetBios(ip)
        val webPorts = openPorts.map { it.port }.filter { it == 80 || it == 8080 }
        val httpFp = if (webPorts.isNotEmpty()) NeighborResolver.probeHttpBanner(ip, webPorts) else null

        val mac = nbInfo?.mac ?: httpFp?.leakedMac
        val macSource = when {
            nbInfo?.mac != null -> MacSource.NETBIOS
            httpFp?.leakedMac != null -> MacSource.HTTP_BANNER
            else -> MacSource.UNAVAILABLE
        }
        val hostname = rdns ?: nbInfo?.hostname ?: "host-${ip.substringAfterLast('.')}"
        val banner = listOfNotNull(httpFp?.banner, ssdpHint).joinToString(" · ").ifBlank { null }

        val vendor = if (mac != null) OuiLookup.resolveVendor(mac) else "Resolving..."
        val match = BssidMatcher.evaluateOrHeuristic(
            connectedBssid = wifi.bssid,
            hostMac = mac,
            openPorts = openPorts,
            httpBanner = banner,
            hostname = hostname,
            isGateway = ip == wifi.gatewayIp,
            isSelf = ip == wifi.deviceIp
        )
        val category = DeviceClassifier.classify(
            isSelf = ip == wifi.deviceIp,
            isGateway = ip == wifi.gatewayIp,
            matchKind = match.kind,
            openPorts = openPorts,
            vendor = vendor,
            hostname = hostname,
            httpBanner = banner
        )

        return DiscoveredHost(
            ip = ip,
            hostname = hostname,
            mac = mac,
            macSource = macSource,
            vendor = vendor,
            latencyMs = latency,
            isGateway = ip == wifi.gatewayIp,
            isSelf = ip == wifi.deviceIp,
            openPorts = openPorts,
            match = match,
            httpBanner = banner,
            category = category
        )
    }

    private fun enumerateHosts(ip: String, prefix: Int): List<String> {
        val clamped = prefix.coerceIn(16, 30)
        val mask = -1 shl (32 - clamped)
        val net = ipToLong(ip).toInt() and mask
        val broadcast = net or mask.inv()
        val result = ArrayList<String>((broadcast - net - 1).coerceAtLeast(0))
        var cur = net + 1
        while (cur < broadcast) {
            result.add(longToIp(cur.toLong() and 0xFFFFFFFFL))
            cur++
        }
        return result
    }

    private fun ipToLong(ip: String): Long =
        ip.split(".").fold(0L) { acc, octet -> (acc shl 8) or (octet.toLongOrNull() ?: 0L) }

    private fun longToIp(value: Long): String =
        listOf(24, 16, 8, 0).joinToString(".") { shift -> ((value ushr shift) and 0xFF).toString() }

    companion object {
        fun countUsableHosts(prefixLength: Int): Int {
            val clamped = prefixLength.coerceIn(16, 30)
            val hostBits = 32 - clamped
            return ((1L shl hostBits) - 2L).coerceAtLeast(0L).toInt()
        }
    }
}
