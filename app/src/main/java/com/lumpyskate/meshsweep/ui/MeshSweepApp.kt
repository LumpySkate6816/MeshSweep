package com.lumpyskate.meshsweep.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumpyskate.meshsweep.data.AccentPreset
import com.lumpyskate.meshsweep.data.BssidMatchKind
import com.lumpyskate.meshsweep.data.DensityMode
import com.lumpyskate.meshsweep.data.DiscoveredHost
import com.lumpyskate.meshsweep.data.ScanHistoryStore
import com.lumpyskate.meshsweep.data.ScanSnapshot
import com.lumpyskate.meshsweep.data.ThemeSettings
import com.lumpyskate.meshsweep.data.WifiContext
import com.lumpyskate.meshsweep.net.OuiLookup
import com.lumpyskate.meshsweep.net.ReportExporter
import com.lumpyskate.meshsweep.net.SubnetScannerEngine
import com.lumpyskate.meshsweep.net.WifiContextProvider
import com.lumpyskate.meshsweep.ui.theme.LocalHostRowVerticalPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeshSweepApp(
    state: ScannerUiState,
    themeSettings: ThemeSettings,
    history: List<ScanSnapshot>,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onStartScan: () -> Unit,
    onStartScanWithPrefix: (Int?) -> Unit,
    onDismissLargePrompt: () -> Unit,
    onStopScan: () -> Unit,
    onSetConcurrency: (Int) -> Unit,
    onSetFilter: (HostFilter) -> Unit,
    onSetSearch: (String) -> Unit,
    onSelectHost: (DiscoveredHost?) -> Unit,
    onRunExtendedPortScan: (String) -> Unit
) {
    var showOuiSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MeshSweep",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    IconButton(onClick = { showHistorySheet = true }) {
                        Icon(Icons.Rounded.History, contentDescription = "Scan history & export")
                    }
                    IconButton(onClick = { showOuiSheet = true }) {
                        Icon(Icons.Rounded.List, contentDescription = "OUI lookup")
                    }
                    IconButton(onClick = { showThemeSheet = true }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Customize style")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                NetworkSummaryCard(
                    wifi = state.wifi,
                    matchedAp = state.matchedApHost,
                    gatewayHost = state.gatewayHost,
                    hasScannedOnce = state.hasScannedOnce,
                    isScanning = state.isScanning,
                    permissionsGranted = state.permissionsGranted,
                    locationEnabled = state.locationEnabled,
                    onRequestPermissions = onRequestPermissions,
                    onOpenLocationSettings = onOpenLocationSettings,
                    onInspectAp = { host -> onSelectHost(host) }
                )
            }

            item(key = "controls") {
                ScanControlCard(
                    state = state,
                    onStartScan = onStartScan,
                    onStopScan = onStopScan,
                    onSetConcurrency = onSetConcurrency
                )
            }

            item(key = "filters") {
                FilterAndSearchSection(
                    state = state,
                    onSetFilter = onSetFilter,
                    onSetSearch = onSetSearch
                )
            }

            if (state.filteredHosts.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when {
                                    state.wifi == null -> "Connect to a Wi-Fi network to begin scanning."
                                    state.isScanning -> "Listening for responding hosts..."
                                    !state.hasScannedOnce -> "Tap Scan Subnet to discover devices and pinpoint your Access Point."
                                    else -> "No hosts match the active filter."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.hasScannedOnce && !state.isScanning && state.hosts.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = {
                                    onSetFilter(HostFilter.ALL)
                                    onSetSearch("")
                                }) {
                                    Text("Show All Devices")
                                }
                            }
                        }
                    }
                }
            } else {
                items(items = state.filteredHosts, key = { it.ip }) { host ->
                    HostRowCard(
                        host = host,
                        onClick = { onSelectHost(host) }
                    )
                }
            }
        }
    }

    val selectedHost = state.selectedHost
    if (selectedHost != null) {
        DeviceDetailSheet(
            host = selectedHost,
            connectedBssid = state.wifi?.bssid ?: WifiContextProvider.REDACTED_BSSID,
            isExtendedScanning = state.isExtendedScanning,
            onRunExtendedPortScan = onRunExtendedPortScan,
            onDismiss = { onSelectHost(null) }
        )
    }

    if (showOuiSheet) {
        OuiLookupSheet(onDismiss = { showOuiSheet = false })
    }

    if (showThemeSheet) {
        ThemeSettingsSheet(
            settings = themeSettings,
            onUpdate = onUpdateTheme,
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showHistorySheet) {
        ScanHistorySheet(
            wifi = state.wifi,
            currentHosts = state.hosts,
            history = history,
            onDeleteSnapshot = onDeleteSnapshot,
            onClearHistory = onClearHistory,
            onDismiss = { showHistorySheet = false }
        )
    }

    if (state.largeSubnetPrompt && state.wifi != null) {
        val count = SubnetScannerEngine.countUsableHosts(state.wifi.prefixLength)
        AlertDialog(
            onDismissRequest = onDismissLargePrompt,
            title = { Text("Large subnet (/${state.wifi.prefixLength})") },
            text = {
                Text("This range covers $count usable IP addresses. Sweeping the full CIDR can take longer and use more battery.")
            },
            confirmButton = {
                Button(onClick = { onStartScanWithPrefix(null) }) {
                    Text("Scan Full /${state.wifi.prefixLength}")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { onStartScanWithPrefix(24) }) {
                    Text("Scan Local /24")
                }
            }
        )
    }
}

@Composable
private fun NetworkSummaryCard(
    wifi: WifiContext?,
    matchedAp: DiscoveredHost?,
    gatewayHost: DiscoveredHost?,
    hasScannedOnce: Boolean,
    isScanning: Boolean,
    permissionsGranted: Boolean,
    locationEnabled: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onInspectAp: (DiscoveredHost) -> Unit
) {
    val context = LocalContext.current

    fun openGatewayAdmin(gatewayIp: String) {
        val ports = gatewayHost?.openPorts?.map { it.port }.orEmpty()
        val scheme = if (ports.contains(443) || ports.contains(8443)) "https" else "http"
        val portSuffix = when {
            ports.contains(443) -> ""
            ports.contains(8443) -> ":8443"
            ports.contains(8080) -> ":8080"
            else -> ""
        }
        val url = "$scheme://$gatewayIp$portSuffix"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "Could not open $url", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (wifi != null) {
                        val band = when {
                            wifi.frequencyMhz >= 5925 -> "6 GHz"
                            wifi.frequencyMhz >= 4900 -> "5 GHz"
                            else -> "2.4 GHz"
                        }
                        "$band · ${wifi.linkSpeedMbps} Mbps · ${wifi.rssiDbm} dBm"
                    } else {
                        "No active Wi-Fi connection"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = wifi?.ssid ?: "Disconnected",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = matchedAp != null) {
                        matchedAp?.let(onInspectAp)
                    }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = when {
                            wifi?.isBssidRedacted == true -> "Matched Access Point · BSSID Redacted"
                            matchedAp != null -> "Matched Access Point · ${matchedAp.match.label}"
                            else -> "Matched Access Point"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = matchedAp?.ip ?: when {
                            wifi?.isBssidRedacted == true -> "Unavailable"
                            isScanning -> "Scanning..."
                            hasScannedOnce -> "No AP matched"
                            else -> "Run scan to match"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    if (matchedAp != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = matchedAp.match.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (wifi != null && wifi.gatewayIp.isNotBlank() && wifi.gatewayIp != "0.0.0.0") {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openGatewayAdmin(wifi.gatewayIp) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Router,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Default Gateway · Admin Page",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = "Open gateway admin page",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = wifi.gatewayIp,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(2.dp))
                        val gwVendor = gatewayHost?.vendor?.takeIf {
                            it.isNotBlank() && it != "MAC hidden by Android" && it != "Resolving..."
                        }
                        Text(
                            text = if (gwVendor != null) {
                                "$gwVendor · Tap to open admin page"
                            } else {
                                "Tap to open admin page in browser"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!permissionsGranted || !locationEnabled || wifi?.isBssidRedacted == true) {
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp).padding(top = 2.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !permissionsGranted -> "Location & Nearby Wi-Fi permissions are needed so Android exposes your BSSID."
                                !locationEnabled -> "System Location Services are off, so Android returns 02:00:00:00:00:00."
                                else -> "BSSID is currently redacted by Android OS."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        if (!permissionsGranted) {
                            OutlinedButton(onClick = onRequestPermissions) {
                                Text("Grant Permissions")
                            }
                        } else if (!locationEnabled) {
                            OutlinedButton(onClick = onOpenLocationSettings) {
                                Text("Enable Location")
                            }
                        }
                    }
                }
            }

            if (wifi != null) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(12.dp))
                SummaryMetric(
                    label = "Connected BSSID",
                    value = wifi.bssid,
                    subtitle = if (!wifi.isBssidRedacted) OuiLookup.resolveVendor(wifi.bssid) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    SummaryMetric(
                        label = "Device IP",
                        value = "${wifi.deviceIp}/${wifi.prefixLength}",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetric(
                        label = "Subnet Mask",
                        value = wifi.netmask,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScanControlCard(
    state: ScannerUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSetConcurrency: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.isScanning) {
                    OutlinedButton(onClick = onStopScan) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Scan")
                    }
                } else {
                    Button(
                        enabled = state.wifi != null,
                        onClick = onStartScan
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.hasScannedOnce) "Rescan Subnet" else "Scan Subnet")
                    }
                }
                Text(
                    text = state.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.totalCount > 0) {
                Spacer(Modifier.height(12.dp))
                val progress = (state.scannedCount.toFloat() / state.totalCount.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Concurrency: ${state.concurrency}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(104.dp)
                )
                Slider(
                    value = state.concurrency.toFloat(),
                    onValueChange = { onSetConcurrency(it.toInt()) },
                    valueRange = 8f..64f,
                    enabled = !state.isScanning,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FilterAndSearchSection(
    state: ScannerUiState,
    onSetFilter: (HostFilter) -> Unit,
    onSetSearch: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.filter == HostFilter.ALL,
                onClick = { onSetFilter(HostFilter.ALL) },
                label = { Text("All (${state.hosts.size})") }
            )
            FilterChip(
                selected = state.filter == HostFilter.AP_GATEWAY,
                onClick = { onSetFilter(HostFilter.AP_GATEWAY) },
                label = { Text("AP & Gateway") }
            )
            FilterChip(
                selected = state.filter == HostFilter.OPEN_PORTS,
                onClick = { onSetFilter(HostFilter.OPEN_PORTS) },
                label = { Text("Open Ports") }
            )
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSetSearch,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search IP, host, MAC, vendor") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSetSearch("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(14.dp)
        )
    }
}

@Composable
private fun HostRowCard(host: DiscoveredHost, onClick: () -> Unit) {
    val isAp = host.match.kind != BssidMatchKind.NONE
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAp) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = LocalHostRowVerticalPadding.current),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = host.ip,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "${host.latencyMs} ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${host.hostname} · ${host.vendor}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val roleText = buildString {
                    append(host.category.label)
                    if (isAp) {
                        append(" · ")
                        append(host.match.label)
                    }
                    if (host.isGateway && host.category.label != "Gateway") {
                        append(" · Gateway")
                    }
                    if (host.openPorts.isNotEmpty()) {
                        append(" · Ports ${host.openPorts.joinToString(",") { it.port.toString() }}")
                    }
                }
                Text(
                    text = roleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Inspect host",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OuiLookupSheet(onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { OuiLookup.search(query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Offline OUI Lookup",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Prefix or vendor (e.g. 74:83:C2, Ubiquiti)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                items(items = results, key = { it.first }) { (prefix, vendor) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = prefix,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Text(
                            text = vendor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSettingsSheet(
    settings: ThemeSettings,
    onUpdate: (ThemeSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val customColor = Color(
        red = settings.customR.coerceIn(0, 255),
        green = settings.customG.coerceIn(0, 255),
        blue = settings.customB.coerceIn(0, 255)
    )
    var hexDraft by remember(settings.customR, settings.customG, settings.customB) {
        mutableStateOf(settings.customHex())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = "Customize Style",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))

            Text("Appearance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !settings.darkTheme,
                    onClick = { onUpdate(settings.copy(darkTheme = false)) },
                    label = { Text("Light") }
                )
                FilterChip(
                    selected = settings.darkTheme,
                    onClick = { onUpdate(settings.copy(darkTheme = true)) },
                    label = { Text("Dark") }
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(14.dp))

            Text("Accent Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            val presets = listOf(
                AccentPreset.TEAL to Color(0xFF0D7480),
                AccentPreset.INDIGO to Color(0xFF3D52D5),
                AccentPreset.EMERALD to Color(0xFF187A53),
                AccentPreset.AMBER to Color(0xFFB35900)
            )
            presets.forEach { (preset, swatch) ->
                val selected = settings.accent == preset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onUpdate(settings.copy(accent = preset)) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(preset.label, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Custom RGB Accent", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (settings.accent == AccentPreset.CUSTOM) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(customColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                )
                OutlinedTextField(
                    value = hexDraft,
                    onValueChange = { raw ->
                        hexDraft = raw.uppercase()
                        val hex = raw.trim().removePrefix("#")
                        if (hex.length == 6 && hex.all { it.isDigit() || it.uppercaseChar() in 'A'..'F' }) {
                            onUpdate(
                                settings.copy(
                                    accent = AccentPreset.CUSTOM,
                                    customR = hex.substring(0, 2).toInt(16),
                                    customG = hex.substring(2, 4).toInt(16),
                                    customB = hex.substring(4, 6).toInt(16)
                                )
                            )
                        }
                    },
                    singleLine = true,
                    label = { Text("Hex") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            RgbSliderRow("R", settings.customR) { r ->
                onUpdate(settings.copy(accent = AccentPreset.CUSTOM, customR = r))
            }
            RgbSliderRow("G", settings.customG) { g ->
                onUpdate(settings.copy(accent = AccentPreset.CUSTOM, customG = g))
            }
            RgbSliderRow("B", settings.customB) { b ->
                onUpdate(settings.copy(accent = AccentPreset.CUSTOM, customB = b))
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(14.dp))

            Text("List Density", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DensityMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.density == mode,
                        onClick = { onUpdate(settings.copy(density = mode)) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RgbSliderRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.width(20.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString().padStart(3, ' '),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.width(34.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanHistorySheet(
    wifi: WifiContext?,
    currentHosts: List<DiscoveredHost>,
    history: List<ScanSnapshot>,
    onDeleteSnapshot: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "History & Reports",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear")
                    }
                }
            }

            if (currentHosts.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            ReportExporter.shareText(
                                context = context,
                                title = "MeshSweep Scan CSV",
                                content = ReportExporter.buildCsv(currentHosts),
                                mimeType = "text/csv"
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.shareText(
                                context = context,
                                title = "MeshSweep Scan JSON",
                                content = ReportExporter.buildJson(wifi, currentHosts),
                                mimeType = "application/json"
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share JSON")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(10.dp))

            if (history.isEmpty()) {
                Text(
                    text = "No saved snapshots yet. Complete a scan to track joined/departed devices and BSSID changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = history, key = { it.id }) { snap ->
                        val idx = history.indexOf(snap)
                        val prevSame = history.drop(idx + 1).firstOrNull { it.ssid == snap.ssid }
                        val diff = ScanHistoryStore.computeDiff(snap, prevSame)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${snap.ssid} · ${snap.bandLabel} · ${snap.rssiDbm} dBm",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onDeleteSnapshot(snap.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete snapshot",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${dateFmt.format(Date(snap.timestampMs))} · ${snap.hosts.size} online · AP ${snap.matchedApIp ?: "—"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "BSSID ${snap.bssid}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (diff != null) {
                                    Spacer(Modifier.height(4.dp))
                                    val alert = if (diff.bssidChanged || diff.apChanged) " · AP/BSSID changed!" else ""
                                    Text(
                                        text = "+${diff.joinedIps.size} joined · -${diff.departedIps.size} departed$alert",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (diff.bssidChanged || diff.apChanged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
