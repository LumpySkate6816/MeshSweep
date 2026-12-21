package com.lumpyskate.meshsweep.net

import com.lumpyskate.meshsweep.data.MacSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

data class NeighborEntry(val mac: String, val source: MacSource)

/**
 * Android 10+ SELinux blocks reading /proc/net/arp directly.
 * Strategy:
 *  1) Invoke `ip neigh show` via ProcessBuilder for the kernel neighbor cache.
 *  2) Trigger active UDP mDNS/SSDP traffic prior to querying so entries populate.
 *  3) Fall back gracefully to MacSource.UNAVAILABLE if OEM policy blocks shell neigh reads.
 */
object NeighborResolver {

    private val lineRegex = Regex("""^(\d+\.\d+\.\d+\.\d+).*?lladdr\s+([0-9a-fA-F:]{17})""")

    suspend fun readNeighborTable(): Map<String, NeighborEntry> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<String, NeighborEntry>()
        val commands = listOf(
            listOf("ip", "-4", "neigh", "show"),
            listOf("ip", "neigh", "show")
        )
        for (cmd in commands) {
            runCatching {
                val process = ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start()
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { line ->
                        val match = lineRegex.find(line) ?: return@forEach
                        val ip = match.groupValues[1]
                        val mac = match.groupValues[2].uppercase()
                        if (mac != "00:00:00:00:00:00") {
                            map[ip] = NeighborEntry(mac = mac, source = MacSource.IP_NEIGH)
                        }
                    }
                }
                process.waitFor()
            }
            if (map.isNotEmpty()) break
        }
        // Permissive/older kernel fallback (silently skipped where SELinux blocks /proc/net/arp)
        if (map.isEmpty()) {
            runCatching {
                java.io.File("/proc/net/arp").useLines { lines ->
                    lines.drop(1).forEach { line ->
                        val cols = line.trim().split(Regex("\\s+"))
                        if (cols.size >= 4 && cols[3].length == 17 && cols[3] != "00:00:00:00:00:00") {
                            map[cols[0]] = NeighborEntry(mac = cols[3].uppercase(), source = MacSource.IP_NEIGH)
                        }
                    }
                }
            }
        }
        map
    }

    private val macRegex = Regex("""([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}""")
    private val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    data class NetBiosInfo(val hostname: String?, val mac: String?)
    data class HttpFingerprint(val banner: String?, val leakedMac: String?)

    /**
     * Fires lightweight multicast SSDP discovery and parses any responding devices
     * (including router/AP SERVER headers and embedded MACs when advertised).
     */
    suspend fun warmMulticastCaches(): Map<String, String> = withContext(Dispatchers.IO) {
        val ssdpHints = mutableMapOf<String, String>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 350
                val ssdpQuery = (
                    "M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 1\r\nST: ssdp:all\r\n\r\n"
                    ).toByteArray()
                socket.send(
                    DatagramPacket(
                        ssdpQuery,
                        ssdpQuery.size,
                        InetAddress.getByName("239.255.255.250"),
                        1900
                    )
                )
                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + 650L
                while (System.currentTimeMillis() < deadline) {
                    val reply = DatagramPacket(buf, buf.size)
                    runCatching { socket.receive(reply) }.onFailure { break }
                    val ip = reply.address.hostAddress ?: continue
                    val body = String(reply.data, 0, reply.length)
                    val serverLine = body.lineSequence()
                        .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    if (!serverLine.isNullOrBlank() && ip !in ssdpHints) {
                        ssdpHints[ip] = serverLine.take(80)
                    }
                }
            }
        }
        ssdpHints
    }

    /**
     * Sends an unprivileged UDP NetBIOS NBSTAT query (port 137) to retrieve
     * both the NetBIOS hostname and 6-byte hardware MAC address (Unit ID).
     * Bypasses Android 11+ ARP table restrictions on Windows, NAS, and Samba routers.
     */
    suspend fun probeNetBios(ip: String): NetBiosInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val query = byteArrayOf(
                0x81.toByte(), 0x01, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                0x20, 0x43, 0x4B,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x00, 0x00, 0x21, 0x00, 0x01
            )
            DatagramSocket().use { socket ->
                socket.soTimeout = 280
                socket.send(DatagramPacket(query, query.size, InetAddress.getByName(ip), 137))
                val buf = ByteArray(1024)
                val packet = DatagramPacket(buf, buf.size)
                socket.receive(packet)
                val data = packet.data
                val len = packet.length
                if (len < 57) return@runCatching null
                val numNames = data[56].toInt() and 0xFF
                var hostname: String? = null
                if (numNames > 0 && len >= 75) {
                    hostname = String(data, 57, 15).trim().takeIf { it.isNotBlank() }
                }
                val macOffset = 57 + (numNames * 18)
                val mac = if (len >= macOffset + 6) {
                    val bytes = (0 until 6).map { "%02X".format(data[macOffset + it]) }
                    val candidate = bytes.joinToString(":")
                    if (candidate != "00:00:00:00:00:00") candidate else null
                } else null
                if (hostname == null && mac == null) null else NetBiosInfo(hostname, mac)
            }
        }.getOrNull()
    }

    /**
     * Performs a lightweight read-only HTTP GET / probe on open web admin ports
     * to capture <title>, Server, Location, WWW-Authenticate, or any advertised MAC.
     */
    suspend fun probeHttpBanner(ip: String, openWebPorts: List<Int>): HttpFingerprint? = withContext(Dispatchers.IO) {
        for (port in openWebPorts) {
            val useTls = port == 443 || port == 8443
            if (useTls) continue // Skip self-signed TLS errors on LAN routers; rely on plain HTTP when open
            val result = runCatching {
                java.net.Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress(ip, port), 350)
                    socket.soTimeout = 450
                    val req = "GET / HTTP/1.1\r\nHost: $ip\r\nUser-Agent: MeshSweep\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().write(req.toByteArray())
                    socket.getOutputStream().flush()
                    val buf = ByteArray(4096)
                    val total = buildString {
                        var readTotal = 0
                        val input = socket.getInputStream()
                        while (readTotal < 4096) {
                            val n = input.read(buf, 0, minOf(buf.size, 4096 - readTotal))
                            if (n <= 0) break
                            append(String(buf, 0, n, Charsets.ISO_8859_1))
                            readTotal += n
                        }
                    }
                    if (total.isBlank()) return@runCatching null
                    val headers = total.substringBefore("\r\n\r\n")
                    val server = headers.lineSequence()
                        .firstOrNull { it.startsWith("Server:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    val location = headers.lineSequence()
                        .firstOrNull { it.startsWith("Location:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    val auth = headers.lineSequence()
                        .firstOrNull { it.startsWith("WWW-Authenticate:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    val title = titleRegex.find(total)?.groupValues?.getOrNull(1)
                        ?.replace(Regex("""\s+"""), " ")?.trim()?.take(60)
                    val macMatch = macRegex.find(total)?.value?.replace("-", ":")?.uppercase()
                        ?.takeIf { it != "00:00:00:00:00:00" && it != "FF:FF:FF:FF:FF:FF" }

                    val bannerParts = listOfNotNull(
                        title?.takeIf { it.isNotBlank() },
                        server?.takeIf { it.isNotBlank() },
                        auth?.takeIf { it.isNotBlank() },
                        location?.takeIf { it.isNotBlank() && it != "/" }?.let { "-> $it" }
                    )
                    val banner = bannerParts.joinToString(" · ").take(120).ifBlank { null }
                    if (banner == null && macMatch == null) null else HttpFingerprint(banner, macMatch)
                }
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }
}
