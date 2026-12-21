package com.lumpyskate.meshsweep.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SnapshotHost(
    val ip: String,
    val hostname: String,
    val categoryLabel: String,
    val mac: String?,
    val vendor: String,
    val isGateway: Boolean,
    val openPorts: List<Int>
)

data class ScanSnapshot(
    val id: String,
    val timestampMs: Long,
    val ssid: String,
    val bssid: String,
    val bandLabel: String,
    val rssiDbm: Int,
    val gatewayIp: String,
    val matchedApIp: String?,
    val subnetCidr: String,
    val hosts: List<SnapshotHost>
)

data class SnapshotDiff(
    val joinedIps: List<String>,
    val departedIps: List<String>,
    val apChanged: Boolean,
    val bssidChanged: Boolean,
    val previousApIp: String?
)

class ScanHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("meshsweep_history", Context.MODE_PRIVATE)
    private val key = "snapshots_v1"
    private val maxEntries = 15

    fun load(): List<ScanSnapshot> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val hostsArr = obj.optJSONArray("hosts") ?: JSONArray()
                    val hosts = buildList {
                        for (j in 0 until hostsArr.length()) {
                            val h = hostsArr.getJSONObject(j)
                            val portsArr = h.optJSONArray("openPorts") ?: JSONArray()
                            val ports = (0 until portsArr.length()).map { portsArr.optInt(it) }
                            add(
                                SnapshotHost(
                                    ip = h.optString("ip"),
                                    hostname = h.optString("hostname"),
                                    categoryLabel = h.optString("categoryLabel", "Unknown"),
                                    mac = h.optString("mac").ifBlank { null },
                                    vendor = h.optString("vendor"),
                                    isGateway = h.optBoolean("isGateway", false),
                                    openPorts = ports
                                )
                            )
                        }
                    }
                    add(
                        ScanSnapshot(
                            id = obj.optString("id"),
                            timestampMs = obj.optLong("timestampMs"),
                            ssid = obj.optString("ssid"),
                            bssid = obj.optString("bssid"),
                            bandLabel = obj.optString("bandLabel"),
                            rssiDbm = obj.optInt("rssiDbm"),
                            gatewayIp = obj.optString("gatewayIp"),
                            matchedApIp = obj.optString("matchedApIp").ifBlank { null },
                            subnetCidr = obj.optString("subnetCidr"),
                            hosts = hosts
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun record(wifi: WifiContext, hosts: List<DiscoveredHost>, matchedApIp: String?): List<ScanSnapshot> {
        val band = when {
            wifi.frequencyMhz >= 5925 -> "6 GHz"
            wifi.frequencyMhz >= 4900 -> "5 GHz"
            else -> "2.4 GHz"
        }
        val snapshot = ScanSnapshot(
            id = "${System.currentTimeMillis()}-${hosts.size}",
            timestampMs = System.currentTimeMillis(),
            ssid = wifi.ssid,
            bssid = wifi.bssid,
            bandLabel = band,
            rssiDbm = wifi.rssiDbm,
            gatewayIp = wifi.gatewayIp,
            matchedApIp = matchedApIp,
            subnetCidr = "${wifi.deviceIp}/${wifi.prefixLength}",
            hosts = hosts.map {
                SnapshotHost(
                    ip = it.ip,
                    hostname = it.hostname,
                    categoryLabel = it.category.label,
                    mac = it.mac,
                    vendor = it.vendor,
                    isGateway = it.isGateway,
                    openPorts = it.openPorts.map { p -> p.port }
                )
            }
        )
        val updated = (listOf(snapshot) + load()).take(maxEntries)
        persist(updated)
        return updated
    }

    fun delete(id: String): List<ScanSnapshot> {
        val updated = load().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun clear(): List<ScanSnapshot> {
        prefs.edit().remove(key).apply()
        return emptyList()
    }

    private fun persist(items: List<ScanSnapshot>) {
        val arr = JSONArray()
        items.forEach { snap ->
            val hostsArr = JSONArray()
            snap.hosts.forEach { h ->
                val portsArr = JSONArray()
                h.openPorts.forEach { portsArr.put(it) }
                hostsArr.put(
                    JSONObject().apply {
                        put("ip", h.ip)
                        put("hostname", h.hostname)
                        put("categoryLabel", h.categoryLabel)
                        put("mac", h.mac ?: "")
                        put("vendor", h.vendor)
                        put("isGateway", h.isGateway)
                        put("openPorts", portsArr)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", snap.id)
                    put("timestampMs", snap.timestampMs)
                    put("ssid", snap.ssid)
                    put("bssid", snap.bssid)
                    put("bandLabel", snap.bandLabel)
                    put("rssiDbm", snap.rssiDbm)
                    put("gatewayIp", snap.gatewayIp)
                    put("matchedApIp", snap.matchedApIp ?: "")
                    put("subnetCidr", snap.subnetCidr)
                    put("hosts", hostsArr)
                }
            )
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    companion object {
        fun computeDiff(current: ScanSnapshot, previous: ScanSnapshot?): SnapshotDiff? {
            if (previous == null) return null
            val curSet = current.hosts.map { it.ip }.toSet()
            val prevSet = previous.hosts.map { it.ip }.toSet()
            return SnapshotDiff(
                joinedIps = current.hosts.map { it.ip }.filter { it !in prevSet },
                departedIps = previous.hosts.map { it.ip }.filter { it !in curSet },
                apChanged = current.matchedApIp != previous.matchedApIp,
                bssidChanged = current.bssid != previous.bssid,
                previousApIp = previous.matchedApIp
            )
        }
    }
}
