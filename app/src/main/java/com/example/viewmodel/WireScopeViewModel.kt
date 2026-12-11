package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DeviceNoteEntity
import com.example.data.local.WireScopeDatabase
import com.example.data.local.WireScopeRepository
import com.example.model.DeviceCategory
import com.example.model.DiscoveredDevice
import com.example.model.InterfaceTransport
import com.example.model.NetworkInterfaceInfo
import com.example.model.OpenPortInfo
import com.example.model.PingEntry
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.GpsFix
import com.example.model.ScanProgress
import com.example.model.ScanSessionSummary
import com.example.model.UsbEthernetAdapter
import com.example.model.WifiAccessPoint
import com.example.network.GoogleMapsExporter
import com.example.network.NetworkScannerEngine
import com.example.network.UsbEthernetMonitor
import com.example.network.VulnerabilityAuditor
import com.example.network.WifiGpsScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class DeviceFilter(val label: String) {
    ALL("All"),
    WIRED_GATEWAY("Gateway / Core"),
    VULNERABLE("Vulnerable"),
    SERVERS("Servers / NAS"),
    IOT("IoT / Printers")
}

enum class WifiApFilter(val label: String) {
    ALL("All APs"),
    MAPPED("With GPS"),
    OPEN_RISK("Open / WEP"),
    FIVE_SIX_GHZ("5 / 6 GHz"),
    TWO_FOUR_GHZ("2.4 GHz")
}

class WireScopeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = WireScopeDatabase.getInstance(application)
    private val repository = WireScopeRepository(database.wireScopeDao())
    private val monitor = UsbEthernetMonitor(application)
    private val scanner = NetworkScannerEngine(application, monitor)
    private val wifiGpsScanner = WifiGpsScanner(application)

    val usbAdapters: StateFlow<List<UsbEthernetAdapter>> = monitor.usbAdapters
    val interfaces: StateFlow<List<NetworkInterfaceInfo>> = monitor.interfaces
    val currentGps: StateFlow<GpsFix?> = wifiGpsScanner.currentGps
    val wifiAccessPoints: StateFlow<List<WifiAccessPoint>> = repository.wifiAccessPoints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanHistory: StateFlow<List<ScanSessionSummary>> = repository.scanHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val deviceNotes: StateFlow<Map<String, DeviceNoteEntity>> = repository.deviceNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _selectedInterfaceName = MutableStateFlow<String?>(null)
    val selectedInterface: StateFlow<NetworkInterfaceInfo?> = combine(
        interfaces,
        _selectedInterfaceName
    ) { list, chosen ->
        list.firstOrNull { it.interfaceName == chosen } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _rawDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = combine(
        _rawDevices,
        deviceNotes
    ) { list, notes ->
        list.map { dev ->
            val key = dev.macAddress ?: dev.ipAddress
            val note = notes[key] ?: notes[dev.ipAddress]
            if (note != null) {
                dev.copy(
                    customAlias = note.customAlias.takeIf { it.isNotBlank() },
                    customNotes = note.notes.takeIf { it.isNotBlank() }
                )
            } else dev
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(DeviceFilter.ALL)
    val selectedFilter: StateFlow<DeviceFilter> = _selectedFilter.asStateFlow()

    val filteredDevices: StateFlow<List<DiscoveredDevice>> = combine(
        devices,
        _searchQuery,
        _selectedFilter
    ) { list, query, filter ->
        val q = query.trim().lowercase()
        list.filter { dev ->
            val matchesFilter = when (filter) {
                DeviceFilter.ALL -> true
                DeviceFilter.WIRED_GATEWAY -> dev.isGateway ||
                    dev.category == DeviceCategory.ROUTER_GATEWAY ||
                    dev.category == DeviceCategory.SWITCH_AP
                DeviceFilter.VULNERABLE -> dev.vulnerabilities.isNotEmpty()
                DeviceFilter.SERVERS -> dev.category == DeviceCategory.SERVER_NAS ||
                    dev.category == DeviceCategory.WORKSTATION
                DeviceFilter.IOT -> dev.category == DeviceCategory.CAMERA_IOT ||
                    dev.category == DeviceCategory.PRINTER ||
                    dev.category == DeviceCategory.SMART_TV
            }
            val matchesQuery = q.isEmpty() ||
                dev.ipAddress.lowercase().contains(q) ||
                dev.displayTitle.lowercase().contains(q) ||
                dev.manufacturer.lowercase().contains(q) ||
                (dev.macAddress?.lowercase()?.contains(q) == true) ||
                dev.openPorts.any { it.port.toString() == q || it.serviceName.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scanProgress = MutableStateFlow(ScanProgress())
    val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

    private val _deepPortAudit = MutableStateFlow(true)
    val deepPortAudit: StateFlow<Boolean> = _deepPortAudit.asStateFlow()

    private val _loadedSnapshotLabel = MutableStateFlow<String?>(null)
    val loadedSnapshotLabel: StateFlow<String?> = _loadedSnapshotLabel.asStateFlow()

    // Tools & per-device diagnostics state
    private val _pingEntries = MutableStateFlow<List<PingEntry>>(emptyList())
    val pingEntries: StateFlow<List<PingEntry>> = _pingEntries.asStateFlow()

    private val _isPinging = MutableStateFlow(false)
    val isPinging: StateFlow<Boolean> = _isPinging.asStateFlow()

    private val _toolPortResults = MutableStateFlow<List<OpenPortInfo>>(emptyList())
    val toolPortResults: StateFlow<List<OpenPortInfo>> = _toolPortResults.asStateFlow()

    private val _isToolScanningPorts = MutableStateFlow(false)
    val isToolScanningPorts: StateFlow<Boolean> = _isToolScanningPorts.asStateFlow()

    private val _dnsResults = MutableStateFlow<List<String>>(emptyList())
    val dnsResults: StateFlow<List<String>> = _dnsResults.asStateFlow()

    private val _isDeviceDeepScanning = MutableStateFlow(false)
    val isDeviceDeepScanning: StateFlow<Boolean> = _isDeviceDeepScanning.asStateFlow()

    // Wi-Fi GPS mapper state
    private val _wifiSearchQuery = MutableStateFlow("")
    val wifiSearchQuery: StateFlow<String> = _wifiSearchQuery.asStateFlow()

    private val _wifiFilter = MutableStateFlow(WifiApFilter.ALL)
    val wifiFilter: StateFlow<WifiApFilter> = _wifiFilter.asStateFlow()

    val filteredWifiAps: StateFlow<List<WifiAccessPoint>> = combine(
        wifiAccessPoints,
        _wifiSearchQuery,
        _wifiFilter
    ) { list, query, filter ->
        val q = query.trim().lowercase()
        list.filter { ap ->
            val matchesFilter = when (filter) {
                WifiApFilter.ALL -> true
                WifiApFilter.MAPPED -> ap.hasGps
                WifiApFilter.OPEN_RISK -> ap.isOpenNetwork
                WifiApFilter.FIVE_SIX_GHZ -> ap.bandLabel == "5 GHz" || ap.bandLabel == "6 GHz"
                WifiApFilter.TWO_FOUR_GHZ -> ap.bandLabel == "2.4 GHz"
            }
            val matchesQuery = q.isEmpty() ||
                ap.ssid.lowercase().contains(q) ||
                ap.bssid.lowercase().contains(q) ||
                ap.manufacturer.lowercase().contains(q) ||
                ap.securityLabel.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isWifiScanning = MutableStateFlow(false)
    val isWifiScanning: StateFlow<Boolean> = _isWifiScanning.asStateFlow()

    private val _isContinuousWifiSurvey = MutableStateFlow(false)
    val isContinuousWifiSurvey: StateFlow<Boolean> = _isContinuousWifiSurvey.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private var scanJob: Job? = null
    private var pingJob: Job? = null
    private var continuousWifiJob: Job? = null

    init {
        monitor.start()
    }

    override fun onCleared() {
        super.onCleared()
        monitor.stop()
        wifiGpsScanner.stopListening()
    }

    fun refreshInterfaces() {
        monitor.refresh()
        _actionFeedback.value = "Refreshed USB & network interfaces"
    }

    fun requestUsbPermission(deviceId: Int) {
        monitor.requestUsbPermission(deviceId)
    }

    fun selectInterface(interfaceName: String) {
        _selectedInterfaceName.value = interfaceName
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: DeviceFilter) {
        _selectedFilter.value = filter
    }

    fun toggleDeepPortAudit(enabled: Boolean) {
        _deepPortAudit.value = enabled
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun startNetworkScan() {
        val targetIface = selectedInterface.value
        if (targetIface == null) {
            _actionFeedback.value = "No active USB Ethernet or Wi-Fi interface found"
            return
        }
        scanJob?.cancel()
        _loadedSnapshotLabel.value = null
        _rawDevices.value = emptyList()

        scanJob = viewModelScope.launch {
            val liveMap = linkedMapOf<String, DiscoveredDevice>()
            val results = scanner.scanSubnet(
                iface = targetIface,
                deepPortAudit = _deepPortAudit.value,
                onProgress = { prog -> _scanProgress.value = prog },
                onDeviceFound = { dev ->
                    synchronized(liveMap) {
                        liveMap[dev.ipAddress] = dev
                        _rawDevices.value = liveMap.values.sortedWith(
                            compareBy<DiscoveredDevice> { !it.isGateway }
                                .thenBy { !it.isLocalDevice }
                                .thenBy { UsbEthernetMonitor.ipToLong(it.ipAddress) }
                        )
                    }
                }
            )
            _rawDevices.value = results
            if (results.isNotEmpty()) {
                repository.saveScanSession(targetIface, results)
            }
        }
    }

    fun stopNetworkScan() {
        scanJob?.cancel()
        _scanProgress.value = _scanProgress.value.copy(
            isScanning = false,
            phase = "Scan stopped"
        )
    }

    fun getDeviceByIp(ip: String): DiscoveredDevice? {
        return devices.value.firstOrNull { it.ipAddress == ip }
    }

    fun saveDeviceAliasAndNotes(device: DiscoveredDevice, alias: String, notes: String) {
        viewModelScope.launch {
            val key = device.macAddress ?: device.ipAddress
            repository.saveDeviceNote(key, alias, notes)
            _actionFeedback.value = "Saved custom device label"
        }
    }

    fun rescanDevicePorts(ip: String, portList: List<Int>) {
        viewModelScope.launch {
            _isDeviceDeepScanning.value = true
            try {
                val foundPorts = scanner.scanCustomPorts(ip, portList)
                _rawDevices.value = _rawDevices.value.map { dev ->
                    if (dev.ipAddress == ip) {
                        val merged = (dev.openPorts + foundPorts)
                            .associateBy { it.port }
                            .values
                            .sortedBy { it.port }
                        val updatedVulns = VulnerabilityAuditor.auditDevice(
                            deviceIp = dev.ipAddress,
                            deviceName = dev.displayTitle,
                            openPorts = merged,
                            isGateway = dev.isGateway
                        )
                        dev.copy(openPorts = merged, vulnerabilities = updatedVulns)
                    } else dev
                }
                _actionFeedback.value = "Port probe complete: ${foundPorts.size} open ports found"
            } finally {
                _isDeviceDeepScanning.value = false
            }
        }
    }

    fun startPing(target: String, count: Int = 8) {
        val clean = target.trim()
        if (clean.isEmpty()) return
        pingJob?.cancel()
        _pingEntries.value = emptyList()
        _isPinging.value = true
        pingJob = viewModelScope.launch {
            try {
                scanner.pingStream(clean, count).collect { entry ->
                    _pingEntries.value = _pingEntries.value + entry
                }
            } finally {
                _isPinging.value = false
            }
        }
    }

    fun stopPing() {
        pingJob?.cancel()
        _isPinging.value = false
    }

    fun runToolPortScan(targetIp: String, ports: List<Int>) {
        val clean = targetIp.trim()
        if (clean.isEmpty() || ports.isEmpty()) return
        viewModelScope.launch {
            _isToolScanningPorts.value = true
            _toolPortResults.value = emptyList()
            try {
                _toolPortResults.value = scanner.scanCustomPorts(clean, ports)
            } finally {
                _isToolScanningPorts.value = false
            }
        }
    }

    fun lookupDns(host: String) {
        val clean = host.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _dnsResults.value = scanner.resolveDns(clean)
        }
    }

    fun sendWakeOnLan(device: DiscoveredDevice) {
        val mac = device.macAddress
        if (mac == null) {
            _actionFeedback.value = "MAC address unavailable for Wake-on-LAN"
            return
        }
        val iface = selectedInterface.value
        val broadcast = if (iface != null) {
            UsbEthernetMonitor.broadcastAddress(iface.ipAddress, iface.prefixLength)
        } else "255.255.255.255"

        viewModelScope.launch {
            val sent = scanner.sendWakeOnLan(mac, broadcast)
            _actionFeedback.value = if (sent) {
                "Sent Wake-on-LAN magic packet to $mac"
            } else {
                "Failed to transmit Wake-on-LAN packet"
            }
        }
    }

    fun loadHistorySession(sessionId: Long) {
        viewModelScope.launch {
            val loaded = repository.loadSessionDevices(sessionId)
            if (loaded != null) {
                val (summary, list) = loaded
                _rawDevices.value = list
                _loadedSnapshotLabel.value = "${summary.transportLabel} • ${summary.subnetCidr}"
                _actionFeedback.value = "Loaded saved scan (${list.size} devices)"
            }
        }
    }

    fun deleteHistorySession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun hasUsbEthernetConnected(): Boolean {
        return interfaces.value.any {
            it.transport == InterfaceTransport.USB_ETHERNET || it.transport == InterfaceTransport.VLAN
        } || usbAdapters.value.any { it.isEthernetCandidate }
    }

    fun startWifiGpsSession() {
        wifiGpsScanner.startListening { results ->
            viewModelScope.launch {
                repository.recordWifiScanResults(results)
                _isWifiScanning.value = false
            }
        }
    }

    fun scanWifiNow() {
        wifiGpsScanner.startListening { results ->
            viewModelScope.launch {
                repository.recordWifiScanResults(results)
                _isWifiScanning.value = false
            }
        }
        _isWifiScanning.value = true
        val (started, immediateResults) = wifiGpsScanner.triggerWifiScan()
        viewModelScope.launch {
            if (immediateResults.isNotEmpty()) {
                repository.recordWifiScanResults(immediateResults)
            }
            if (!started) {
                _isWifiScanning.value = false
                val msg = if (immediateResults.isNotEmpty()) {
                    "Updated ${immediateResults.size} Wi-Fi APs (OS scan throttle active)"
                } else {
                    "Enable Location & Wi-Fi to scan nearby access points"
                }
                _actionFeedback.value = msg
            } else {
                // Ensure spinner clears even if OS delays broadcast
                delay(3500)
                _isWifiScanning.value = false
            }
        }
    }

    fun toggleContinuousWifiSurvey(enabled: Boolean) {
        _isContinuousWifiSurvey.value = enabled
        continuousWifiJob?.cancel()
        if (enabled) {
            continuousWifiJob = viewModelScope.launch {
                while (isActive) {
                    scanWifiNow()
                    delay(10_000L)
                }
            }
        }
    }

    fun updateWifiSearchQuery(query: String) {
        _wifiSearchQuery.value = query
    }

    fun selectWifiFilter(filter: WifiApFilter) {
        _wifiFilter.value = filter
    }

    fun deleteWifiAp(bssid: String) {
        viewModelScope.launch {
            repository.deleteWifiAccessPoint(bssid)
        }
    }

    fun clearWifiSurvey() {
        viewModelScope.launch {
            repository.clearWifiAccessPoints()
            _actionFeedback.value = "Cleared Wi-Fi GPS survey log"
        }
    }

    fun isOsLocationEnabled(): Boolean = wifiGpsScanner.isLocationEnabledInOs()

    fun generateKmlExport(): String = GoogleMapsExporter.toKml(wifiAccessPoints.value)

    fun generateCsvExport(): String = GoogleMapsExporter.toCsv(wifiAccessPoints.value)

    fun createShareFileUri(isKml: Boolean): Uri? {
        val aps = wifiAccessPoints.value.filter { it.hasGps }
        if (aps.isEmpty()) {
            _actionFeedback.value = "No geolocated Wi-Fi APs to export yet"
            return null
        }
        return runCatching {
            val app = getApplication<Application>()
            val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
            val fileName = if (isKml) "wirescope_wifi_survey.kml" else "wirescope_wifi_survey.csv"
            val file = File(exportDir, fileName)
            val content = if (isKml) GoogleMapsExporter.toKml(aps) else GoogleMapsExporter.toCsv(aps)
            file.writeText(content, Charsets.UTF_8)
            FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        }.getOrNull()
    }
}
