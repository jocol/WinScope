package com.example.model

enum class InterfaceTransport(val label: String) {
    USB_ETHERNET("USB Ethernet"),
    WIFI("Wi-Fi"),
    VLAN("802.1Q VLAN"),
    CELLULAR("Cellular"),
    OTHER("Network")
}

data class UsbEthernetAdapter(
    val deviceId: Int,
    val systemName: String,
    val vendorId: Int,
    val productId: Int,
    val vendorName: String,
    val productName: String,
    val chipsetVendor: String,
    val hasPermission: Boolean,
    val interfaceCount: Int,
    val usbClassSummary: String,
    val isEthernetCandidate: Boolean
) {
    val vidPidHex: String
        get() = String.format("%04X:%04X", vendorId, productId)
}

data class NetworkInterfaceInfo(
    val interfaceName: String,
    val displayName: String,
    val transport: InterfaceTransport,
    val ipAddress: String,
    val ipv6Address: String? = null,
    val prefixLength: Int,
    val subnetMask: String,
    val cidr: String,
    val gatewayIp: String? = null,
    val dnsServers: List<String> = emptyList(),
    val macAddress: String? = null,
    val mtu: Int = 1500,
    val vlanId: Int? = null,
    val parentInterface: String? = null,
    val linkSpeedMbps: Int? = null,
    val ssid: String? = null,
    val isUp: Boolean = true,
    val isValidated: Boolean = false,
    val isDefaultRoute: Boolean = false,
    val usbAdapter: UsbEthernetAdapter? = null
)

enum class VulnerabilitySeverity(val label: String, val weight: Int) {
    CRITICAL("Critical", 40),
    HIGH("High", 25),
    MEDIUM("Medium", 12),
    LOW("Low", 5),
    INFO("Info", 1)
}

data class OpenPortInfo(
    val port: Int,
    val protocol: String = "TCP",
    val serviceName: String,
    val banner: String? = null,
    val riskLevel: VulnerabilitySeverity = VulnerabilitySeverity.INFO,
    val description: String = ""
)

data class VulnerabilityFinding(
    val id: String,
    val title: String,
    val severity: VulnerabilitySeverity,
    val cveOrCwe: String,
    val affectedPort: Int?,
    val affectedService: String,
    val description: String,
    val remediation: String,
    val deviceIp: String,
    val deviceName: String
)

enum class DeviceCategory(val label: String) {
    ROUTER_GATEWAY("Gateway / Router"),
    SWITCH_AP("Switch / AP"),
    SERVER_NAS("Server / NAS"),
    WORKSTATION("Workstation"),
    MOBILE("Mobile / Tablet"),
    PRINTER("Printer"),
    CAMERA_IOT("Camera / IoT"),
    SMART_TV("Media / TV"),
    UNKNOWN("Network Device")
}

data class DiscoveredDevice(
    val ipAddress: String,
    val ipv6Address: String? = null,
    val macAddress: String? = null,
    val macStatusNote: String? = null,
    val hostname: String? = null,
    val netbiosName: String? = null,
    val customAlias: String? = null,
    val customNotes: String? = null,
    val manufacturer: String = "Unknown Vendor",
    val ouiPrefix: String? = null,
    val category: DeviceCategory = DeviceCategory.UNKNOWN,
    val rttMs: Int? = null,
    val isGateway: Boolean = false,
    val isLocalDevice: Boolean = false,
    val interfaceName: String = "",
    val vlanId: Int? = null,
    val openPorts: List<OpenPortInfo> = emptyList(),
    val vulnerabilities: List<VulnerabilityFinding> = emptyList(),
    val discoveredAtMs: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = customAlias?.takeIf { it.isNotBlank() }
            ?: netbiosName?.takeIf { it.isNotBlank() }
            ?: hostname?.takeIf { it.isNotBlank() && it != ipAddress }
            ?: if (isGateway) "Network Gateway" else if (isLocalDevice) "This Android Device" else manufacturer

    val highestSeverity: VulnerabilitySeverity?
        get() = vulnerabilities.minByOrNull { it.severity.ordinal }?.severity

    val securityScore: Int
        get() {
            val penalty = vulnerabilities.sumOf { it.severity.weight }
            return (100 - penalty).coerceIn(0, 100)
        }
}

data class ScanProgress(
    val isScanning: Boolean = false,
    val phase: String = "",
    val scannedHosts: Int = 0,
    val totalHosts: Int = 0,
    val foundCount: Int = 0
) {
    val fraction: Float
        get() = if (totalHosts <= 0) 0f else (scannedHosts.toFloat() / totalHosts.toFloat()).coerceIn(0f, 1f)
}

data class PingEntry(
    val sequence: Int,
    val target: String,
    val success: Boolean,
    val rttMs: Int?,
    val method: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ScanSessionSummary(
    val id: Long,
    val timestampMs: Long,
    val interfaceName: String,
    val transportLabel: String,
    val subnetCidr: String,
    val gatewayIp: String?,
    val vlanId: Int?,
    val deviceCount: Int,
    val vulnerabilityCount: Int,
    val criticalCount: Int,
    val highCount: Int
)

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val provider: String,
    val timestampMs: Long
)

data class WifiAccessPoint(
    val bssid: String,
    val ssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val bandLabel: String,
    val channelWidthLabel: String,
    val capabilities: String,
    val securityLabel: String,
    val manufacturer: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val seenCount: Int = 1,
    val lastSeenMs: Long = System.currentTimeMillis()
) {
    val hasGps: Boolean
        get() = latitude != null && longitude != null

    val isOpenNetwork: Boolean
        get() = securityLabel == "Open" || securityLabel == "WEP"
}

