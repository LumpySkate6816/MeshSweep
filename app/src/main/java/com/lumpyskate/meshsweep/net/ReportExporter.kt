package com.lumpyskate.meshsweep.net

import android.content.Context
import android.content.Intent
import com.lumpyskate.meshsweep.data.DiscoveredHost
import com.lumpyskate.meshsweep.data.WifiContext
import org.json.JSONArray
import org.json.JSONObject

object ReportExporter {

    private fun csvEscape(value: String): String {
        return if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun buildCsv(hosts: List<DiscoveredHost>): String = buildString {
        appendLine("IP Address,Hostname,Category,MAC Address,Vendor,MAC Source,Latency (ms),Gateway,BSSID Match,Open Ports")
        hosts.forEach { h ->
            val fields = listOf(
                h.ip,
                h.hostname,
                h.category.label,
                h.mac ?: "",
                h.vendor,
                h.macSource.name,
                h.latencyMs.toString(),
                if (h.isGateway) "Yes" else "No",
                h.match.label,
                h.openPorts.joinToString(";") { it.port.toString() }
            )
            appendLine(fields.joinToString(",") { csvEscape(it) })
        }
    }

    fun buildJson(wifi: WifiContext?, hosts: List<DiscoveredHost>): String {
        val arr = JSONArray()
        hosts.forEach { h ->
            val ports = JSONArray()
            h.openPorts.forEach { p ->
                ports.put(
                    JSONObject().apply {
                        put("port", p.port)
                        put("protocol", p.protocol)
                        put("service", p.service)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("ip", h.ip)
                    put("hostname", h.hostname)
                    put("category", h.category.label)
                    put("mac", h.mac ?: JSONObject.NULL)
                    put("macSource", h.macSource.name)
                    put("vendor", h.vendor)
                    put("latencyMs", h.latencyMs)
                    put("isGateway", h.isGateway)
                    put("bssidMatch", h.match.label)
                    put("openPorts", ports)
                }
            )
        }
        return JSONObject().apply {
            put("ssid", wifi?.ssid ?: "")
            put("bssid", wifi?.bssid ?: "")
            put("gatewayIp", wifi?.gatewayIp ?: "")
            put("hostCount", hosts.size)
            put("hosts", arr)
        }.toString(2)
    }

    fun shareText(context: Context, title: String, content: String, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
