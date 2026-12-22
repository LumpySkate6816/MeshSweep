package com.lumpyskate.meshsweep.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumpyskate.meshsweep.data.BssidMatchKind
import com.lumpyskate.meshsweep.data.DeviceCategory
import com.lumpyskate.meshsweep.data.DiscoveredHost
import com.lumpyskate.meshsweep.data.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailSheet(
    host: DiscoveredHost,
    connectedBssid: String,
    isExtendedScanning: Boolean,
    onRunExtendedPortScan: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun copyText(label: String, value: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, String.format(s.copiedSuffix, label), Toast.LENGTH_SHORT).show()
    }

    val hasWebPort = host.openPorts.any { it.port == 80 || it.port == 443 || it.port == 8080 || it.port == 8443 }
    val adminScheme = if (host.openPorts.any { it.port == 443 || it.port == 8443 }) "https" else "http"
    val adminPort = when {
        host.openPorts.any { it.port == 443 } -> ""
        host.openPorts.any { it.port == 8443 } -> ":8443"
        host.openPorts.any { it.port == 8080 } -> ":8080"
        else -> ""
    }
    val adminUrl = "$adminScheme://${host.ip}$adminPort"
    val categoryDisplay = s.categoryName(host.category)
    val matchDisplay = s.matchName(host.match.kind)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = buildString {
                    append(categoryDisplay)
                    if (host.isGateway && host.category != DeviceCategory.GATEWAY) {
                        append(" · ")
                        append(s.defaultGatewayBadge)
                    }
                    if (host.match.kind != BssidMatchKind.NONE) {
                        append(" · ")
                        append(matchDisplay)
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = host.ip,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "${host.hostname} · ${s.formatVendor(host.vendor)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(12.dp))

            DetailCopyRow(
                label = s.categoryLabel,
                value = categoryDisplay,
                copyCd = s.cdCopy,
                onCopy = null
            )
            DetailCopyRow(
                label = s.ipAddressLabel,
                value = host.ip,
                copyCd = s.cdCopy,
                onCopy = { copyText("IP", host.ip) }
            )
            DetailCopyRow(
                label = s.macAddressLabel,
                value = host.mac ?: s.unavailable,
                copyCd = s.cdCopy,
                onCopy = host.mac?.let { mac -> { copyText("MAC", mac) } }
            )
            DetailCopyRow(
                label = s.macSourceLabel,
                value = s.macSourceName(host.macSource),
                copyCd = s.cdCopy,
                onCopy = null
            )
            DetailCopyRow(
                label = s.responseTimeLabel,
                value = "${host.latencyMs} ms",
                copyCd = s.cdCopy,
                onCopy = null
            )

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(12.dp))

            Text(
                text = s.bssidComparison,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$matchDisplay — ${s.matchExplanation(host.match)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${s.connectedBssid}: $connectedBssid",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!host.httpBanner.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format(s.httpBannerPrefix, host.httpBanner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(s.openPortsCount, host.openPorts.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    enabled = !isExtendedScanning,
                    onClick = { onRunExtendedPortScan(host.ip) }
                ) {
                    if (isExtendedScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(if (isExtendedScanning) s.scanningButton else s.scanExtended)
                }
            }

            Spacer(Modifier.height(8.dp))
            if (host.openPorts.isEmpty()) {
                Text(
                    text = s.noOpenPorts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                host.openPorts.forEach { openPort ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${openPort.port}/${openPort.protocol}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Text(
                            text = openPort.service,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (hasWebPort || host.isGateway) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adminUrl)))
                        }.onFailure {
                            Toast.makeText(context, String.format(s.couldNotOpenUrl, adminUrl), Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(s.openAdminWebUi)
                }
            }
        }
    }
}

@Composable
private fun DetailCopyRow(
    label: String,
    value: String,
    copyCd: String,
    onCopy: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )
            if (onCopy != null) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = String.format(copyCd, label),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
