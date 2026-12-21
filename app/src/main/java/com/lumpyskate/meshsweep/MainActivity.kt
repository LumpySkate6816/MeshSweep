package com.lumpyskate.meshsweep

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.lumpyskate.meshsweep.data.ScanHistoryStore
import com.lumpyskate.meshsweep.data.ThemePrefs
import com.lumpyskate.meshsweep.net.WifiContextProvider
import com.lumpyskate.meshsweep.ui.MeshSweepApp
import com.lumpyskate.meshsweep.ui.ScannerViewModel
import com.lumpyskate.meshsweep.ui.theme.MeshSweepTheme

class MainActivity : ComponentActivity() {

    private lateinit var wifiProvider: WifiContextProvider
    private lateinit var themePrefs: ThemePrefs
    private lateinit var historyStore: ScanHistoryStore
    private val viewModel: ScannerViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updatePermissionState()
        wifiProvider.restart()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        wifiProvider = WifiContextProvider(this)
        themePrefs = ThemePrefs(this)
        historyStore = ScanHistoryStore(this)

        updatePermissionState()
        if (!hasRequiredPermissions()) {
            launchPermissionPrompt()
        }

        setContent {
            var themeSettings by remember { mutableStateOf(themePrefs.load()) }
            var history by remember { mutableStateOf(historyStore.load()) }
            var wasScanning by remember { mutableStateOf(false) }

            val uiState by viewModel.uiState.collectAsState()
            val wifi by wifiProvider.contextFlow.collectAsState()

            LaunchedEffect(wifi) {
                viewModel.onWifiUpdated(wifi)
            }

            LaunchedEffect(uiState.isScanning) {
                if (wasScanning && !uiState.isScanning && uiState.hasScannedOnce) {
                    val activeWifi = uiState.wifi
                    if (activeWifi != null && uiState.hosts.isNotEmpty()) {
                        history = historyStore.record(
                            wifi = activeWifi,
                            hosts = uiState.hosts,
                            matchedApIp = uiState.matchedApHost?.ip
                        )
                    }
                }
                wasScanning = uiState.isScanning
            }

            MeshSweepTheme(settings = themeSettings) {
                MeshSweepApp(
                    state = uiState,
                    themeSettings = themeSettings,
                    history = history,
                    onUpdateTheme = { next ->
                        themeSettings = next
                        themePrefs.save(next)
                    },
                    onDeleteSnapshot = { id -> history = historyStore.delete(id) },
                    onClearHistory = { history = historyStore.clear() },
                    onRequestPermissions = { launchPermissionPrompt() },
                    onOpenLocationSettings = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        }
                    },
                    onStartScan = { viewModel.requestScan() },
                    onStartScanWithPrefix = { prefix -> viewModel.startScan(prefix) },
                    onDismissLargePrompt = { viewModel.dismissLargeSubnetPrompt() },
                    onStopScan = { viewModel.stopScan() },
                    onSetConcurrency = { viewModel.setConcurrency(it) },
                    onSetFilter = { viewModel.setFilter(it) },
                    onSetSearch = { viewModel.setSearchQuery(it) },
                    onSelectHost = { viewModel.selectHost(it) },
                    onRunExtendedPortScan = { ip -> viewModel.runExtendedPortScan(ip) }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        wifiProvider.start()
        updatePermissionState()
    }

    override fun onStop() {
        wifiProvider.stop()
        super.onStop()
    }

    private fun requiredPermissions(): Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }.toTypedArray()

    private fun hasRequiredPermissions(): Boolean = requiredPermissions().all { perm ->
        ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun updatePermissionState() {
        viewModel.onPermissionStatus(
            granted = hasRequiredPermissions(),
            locationEnabled = wifiProvider.isLocationEnabled()
        )
    }

    private fun launchPermissionPrompt() {
        permissionLauncher.launch(requiredPermissions())
    }
}
