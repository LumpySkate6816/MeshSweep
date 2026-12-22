package com.lumpyskate.meshsweep.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumpyskate.meshsweep.data.BssidMatchKind
import com.lumpyskate.meshsweep.data.DiscoveredHost
import com.lumpyskate.meshsweep.data.WifiContext
import com.lumpyskate.meshsweep.net.DeviceClassifier
import com.lumpyskate.meshsweep.net.SubnetScannerEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HostFilter { ALL, AP_GATEWAY, OPEN_PORTS }

enum class ScanStatus { READY, SCANNING, PROBING, COMPLETE, STOPPED, ERROR }

data class ScannerUiState(
    val wifi: WifiContext? = null,
    val permissionsGranted: Boolean = false,
    val locationEnabled: Boolean = true,
    val isScanning: Boolean = false,
    val isExtendedScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val hosts: List<DiscoveredHost> = emptyList(),
    val filter: HostFilter = HostFilter.ALL,
    val searchQuery: String = "",
    val selectedHostIp: String? = null,
    val concurrency: Int = 32,
    val largeSubnetPrompt: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val status: ScanStatus = ScanStatus.READY,
    val statusArg1: Int = 0,
    val statusArg2: Int = 0,
    val statusError: String? = null,
    val statusText: String = "Ready to scan"
) {
    val selectedHost: DiscoveredHost?
        get() = hosts.firstOrNull { it.ip == selectedHostIp }

    val matchedApHost: DiscoveredHost?
        get() = hosts.firstOrNull { it.match.kind == BssidMatchKind.EXACT }
            ?: hosts.firstOrNull { it.match.kind == BssidMatchKind.NEAR_RADIO }
            ?: hosts.filter { it.match.kind == BssidMatchKind.HEURISTIC_AP }.maxByOrNull { it.match.score }

    val gatewayHost: DiscoveredHost?
        get() = hosts.firstOrNull { it.isGateway }

    val filteredHosts: List<DiscoveredHost>
        get() {
            val q = searchQuery.trim().lowercase()
            return hosts.filter { host ->
                val matchesTab = when (filter) {
                    HostFilter.ALL -> true
                    HostFilter.AP_GATEWAY -> host.isGateway || host.match.kind != BssidMatchKind.NONE
                    HostFilter.OPEN_PORTS -> host.openPorts.isNotEmpty()
                }
                if (!matchesTab) return@filter false
                if (q.isEmpty()) return@filter true
                host.ip.lowercase().contains(q) ||
                    host.hostname.lowercase().contains(q) ||
                    host.vendor.lowercase().contains(q) ||
                    host.category.label.lowercase().contains(q) ||
                    (host.mac?.lowercase()?.contains(q) == true)
            }
        }
}

class ScannerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    fun onWifiUpdated(wifi: WifiContext?) {
        _uiState.update { it.copy(wifi = wifi) }
    }

    fun onPermissionStatus(granted: Boolean, locationEnabled: Boolean) {
        _uiState.update {
            it.copy(permissionsGranted = granted, locationEnabled = locationEnabled)
        }
    }

    fun setFilter(filter: HostFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setConcurrency(permits: Int) {
        _uiState.update { it.copy(concurrency = permits.coerceIn(8, 64)) }
    }

    fun selectHost(host: DiscoveredHost?) {
        _uiState.update { it.copy(selectedHostIp = host?.ip) }
    }

    fun dismissLargeSubnetPrompt() {
        _uiState.update { it.copy(largeSubnetPrompt = false) }
    }

    fun requestScan() {
        val wifi = _uiState.value.wifi ?: return
        val usable = SubnetScannerEngine.countUsableHosts(wifi.prefixLength)
        if (usable > 512) {
            _uiState.update { it.copy(largeSubnetPrompt = true) }
        } else {
            startScan(overridePrefix = null)
        }
    }

    fun startScan(overridePrefix: Int? = null) {
        val wifi = _uiState.value.wifi ?: return
        val activePrefix = overridePrefix ?: wifi.prefixLength
        val total = SubnetScannerEngine.countUsableHosts(activePrefix)
        val concurrency = _uiState.value.concurrency

        scanJob?.cancel()
        _uiState.update {
            it.copy(
                largeSubnetPrompt = false,
                isScanning = true,
                hasScannedOnce = true,
                scannedCount = 0,
                totalCount = total,
                hosts = emptyList(),
                selectedHostIp = null,
                status = ScanStatus.SCANNING,
                statusArg1 = activePrefix,
                statusArg2 = 0,
                statusError = null,
                statusText = "Scanning /$activePrefix..."
            )
        }

        val engine = SubnetScannerEngine(maxConcurrency = concurrency)
        scanJob = viewModelScope.launch {
            try {
                val results = engine.scanSubnet(
                    wifi = wifi,
                    overridePrefix = overridePrefix
                ) { done, max, host ->
                    _uiState.update { current ->
                        val nextHosts = if (host != null && current.hosts.none { it.ip == host.ip }) {
                            current.hosts + host
                        } else {
                            current.hosts
                        }
                        current.copy(
                            scannedCount = done,
                            totalCount = max,
                            hosts = nextHosts,
                            status = ScanStatus.PROBING,
                            statusArg1 = done,
                            statusArg2 = max,
                            statusText = "Probing hosts ($done / $max)"
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        hosts = results,
                        scannedCount = total,
                        status = ScanStatus.COMPLETE,
                        statusArg1 = results.size,
                        statusArg2 = total,
                        statusText = "Scan complete · ${results.size} online"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        status = ScanStatus.STOPPED,
                        statusText = "Scan stopped"
                    )
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "unknown"
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        status = ScanStatus.ERROR,
                        statusError = msg,
                        statusText = "Scan error: $msg"
                    )
                }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
    }

    fun runExtendedPortScan(ip: String) {
        if (_uiState.value.isExtendedScanning) return
        _uiState.update { it.copy(isExtendedScanning = true) }
        val engine = SubnetScannerEngine()
        viewModelScope.launch {
            try {
                val extra = engine.probePorts(ip, engine.extendedPorts)
                _uiState.update { state ->
                    val updated = state.hosts.map { host ->
                        if (host.ip != ip) host
                        else {
                            val merged = (host.openPorts + extra).distinctBy { it.port }.sortedBy { it.port }
                            val updatedCategory = DeviceClassifier.classify(
                                isSelf = host.isSelf,
                                isGateway = host.isGateway,
                                matchKind = host.match.kind,
                                openPorts = merged,
                                vendor = host.vendor,
                                hostname = host.hostname,
                                httpBanner = host.httpBanner
                            )
                            host.copy(openPorts = merged, category = updatedCategory)
                        }
                    }
                    state.copy(hosts = updated, isExtendedScanning = false)
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isExtendedScanning = false) }
            }
        }
    }
}
